package edu.ejemplo.nucleo.plataforma

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import edu.ejemplo.nucleo.aula.ClienteVps
import edu.ejemplo.nucleo.broker.AlmacenDeConsentimientos
import edu.ejemplo.nucleo.broker.Decision
import edu.ejemplo.nucleo.broker.Sesion
import edu.ejemplo.nucleo.registro.AlmacenDeCatalogo
import java.util.Base64

/*
 * Almacenamiento privado del núcleo (aislado por el sistema operativo: solo el UID del núcleo puede leerlo).
 * En un despliegue real, la sesión y la clave de seudónimos deberían protegerse además con Android Keystore.
 */

class AlmacenCatalogoPrefs(contexto: Context) : AlmacenDeCatalogo {
    private val prefs = contexto.getSharedPreferences("catalogo", Context.MODE_PRIVATE)
    override fun guardar(json: String) = prefs.edit().putString("ultima_copia", json).apply()
    override fun leer(): String? = prefs.getString("ultima_copia", null)
}

/**
 * Decisiones de consentimiento por servicio y ámbito. Con cada servicio se guarda además el momento
 * en que se instaló su paquete (firstInstallTime): si el servicio se desinstala y se vuelve a instalar
 * mientras el núcleo no está en ejecución, ese valor cambia y las decisiones anteriores se invalidan
 * (ADR-007, punto 5), aunque el aviso PACKAGE_REMOVED no haya llegado.
 */
class AlmacenConsentimientosPrefs(private val contexto: Context) : AlmacenDeConsentimientos {
    private val prefs = contexto.getSharedPreferences("consentimientos", Context.MODE_PRIVATE)
    private fun clave(servicio: String, ambito: String) = "$servicio|$ambito"
    private fun claveInstalacion(servicio: String) = "$servicio#instalacion"

    override fun decision(servicio: String, ambito: String): Decision? {
        if (reinstalado(servicio)) {
            olvidar(servicio)
            return null
        }
        return prefs.getString(clave(servicio, ambito), null)?.let { runCatching { Decision.valueOf(it) }.getOrNull() }
    }

    override fun guardar(servicio: String, ambito: String, decision: Decision) {
        val editor = prefs.edit().putString(clave(servicio, ambito), decision.name)
        instalacion(servicio)?.let { editor.putLong(claveInstalacion(servicio), it) }
        editor.apply()
    }

    override fun olvidar(servicio: String) {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("$servicio|") || it == claveInstalacion(servicio) }.forEach { editor.remove(it) }
        editor.apply()
    }

    /** Decisiones guardadas como (servicio, ámbito) → decisión, para la pantalla de permisos de la aplicación base. */
    fun todas(): Map<Pair<String, String>, String> = prefs.all
        .filterKeys { '|' in it }
        .map { (k, v) -> k.substringBefore('|') to k.substringAfter('|') to v.toString() }
        .toMap()

    fun revocar(servicio: String, ambito: String) {
        val editor = prefs.edit().remove(clave(servicio, ambito))
        // Sin decisiones restantes, tampoco se conserva el momento de instalación del servicio.
        if (prefs.all.keys.none { it.startsWith("$servicio|") && it != clave(servicio, ambito) }) editor.remove(claveInstalacion(servicio))
        editor.apply()
    }

    /**
     * Invalida las decisiones de los servicios que ya no están registrados y de los que se reinstalaron
     * (otro momento de instalación). Cubre los retiros, las deshabilitaciones y las reinstalaciones
     * ocurridos mientras el núcleo no estaba en ejecución (sin aviso del sistema).
     */
    fun conservarSolo(registrados: Set<String>) {
        prefs.all.keys.map { it.substringBefore('|').substringBefore('#') }.toSet()
            .filter { it !in registrados || reinstalado(it) }.forEach(::olvidar)
    }

    private fun reinstalado(servicio: String): Boolean {
        val guardado = prefs.getLong(claveInstalacion(servicio), SIN_DATO)
        return guardado != SIN_DATO && guardado != instalacion(servicio)
    }

    private fun instalacion(servicio: String): Long? = try {
        if (Build.VERSION.SDK_INT >= 33) {
            contexto.packageManager.getPackageInfo(servicio, PackageManager.PackageInfoFlags.of(0)).firstInstallTime
        } else {
            @Suppress("DEPRECATION")
            contexto.packageManager.getPackageInfo(servicio, 0).firstInstallTime
        }
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private companion object { const val SIN_DATO = -1L }
}

class AlmacenSesion(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    fun guardar(token: String, s: Sesion) = prefs.edit()
        .putString("token", token)
        .putString("id", s.idEstudiante)
        .putString("nombre", s.nombre)
        .putString("clave", Base64.getEncoder().encodeToString(s.claveSeudonimos))
        .apply()

    fun restaurar(cliente: ClienteVps) {
        val token = prefs.getString("token", null) ?: return
        val id = prefs.getString("id", null) ?: return
        val nombre = prefs.getString("nombre", null) ?: return
        val clave = prefs.getString("clave", null) ?: return
        cliente.restaurarSesion(token, Sesion(id, nombre, Base64.getDecoder().decode(clave)))
    }

    fun borrar() = prefs.edit().clear().apply()
}
