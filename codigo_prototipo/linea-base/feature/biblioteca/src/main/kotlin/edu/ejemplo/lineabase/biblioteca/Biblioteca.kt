package edu.ejemplo.lineabase.biblioteca

import android.content.Context
import edu.ejemplo.lineabase.core.Institucion
import edu.ejemplo.lineabase.core.ModoDePrueba
import edu.ejemplo.lineabase.core.Tarjeta
import edu.ejemplo.lineabase.core.jsonLineaBase
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

@Serializable
data class Prestamo(val titulo: String, val vence: String)

@Serializable
private data class Prestamos(val prestamos: List<Prestamo>)

fun Prestamo.vencePronto(hoy: LocalDate = LocalDate.now()): Boolean =
    runCatching { !LocalDate.parse(vence).isAfter(hoy.plusDays(3)) }.getOrDefault(false)

/** Módulo Biblioteca: misma funcionalidad que el servicio del modelo (Anexo H, Tabla H.1). */
class Biblioteca(contexto: Context, private val institucion: Institucion, private val urlServidor: String) {
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    private val prefs = contexto.getSharedPreferences("biblioteca", Context.MODE_PRIVATE)

    /** Equivalente a la operación ESTADO del contrato. */
    suspend fun estado(): String {
        ModoDePrueba.aplicar(MODULO)
        return "OK"
    }

    /** null si no hay conexión. */
    fun prestamos(): List<Prestamo>? = try {
        ModoDePrueba.comprobarRed(MODULO)
        val seudonimo = institucion.seudonimo(ID_SERVICIO) ?: throw IOException("sin sesión")
        http.newCall(Request.Builder().url(urlServidor + "prestamos/" + seudonimo).build()).execute().use { r ->
            if (!r.isSuccessful) null else jsonLineaBase.decodeFromString(Prestamos.serializer(), r.body!!.string()).prestamos
        }
    } catch (e: IOException) {
        null
    }?.also { lista ->
        prefs.edit().putInt("por_vencer", lista.count { it.vencePronto() }).putBoolean("hay_datos", true).apply()
    }

    fun tarjeta(): Tarjeta {
        val texto = if (!prefs.getBoolean("hay_datos", false)) {
            "Abre Biblioteca para ver tus préstamos."
        } else {
            when (val n = prefs.getInt("por_vencer", 0)) {
                0 -> "No tienes préstamos por vencer."
                1 -> "1 préstamo vence en los próximos 3 días."
                else -> "$n préstamos vencen en los próximos 3 días."
            }
        }
        return Tarjeta("Préstamos por vencer", texto)
    }

    companion object {
        const val MODULO = "biblioteca"
        const val ID_SERVICIO = "edu.ejemplo.servicio.biblioteca"
    }
}
