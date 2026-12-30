package edu.ejemplo.kit.anfitrion

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

/** Constantes del contrato v0.2 (contrato/PROTOCOLO.md). */
object Contrato {
    const val VERSION = "0.2"
    const val ACCION_SERVICIO = "edu.ejemplo.contrato.SERVICIO"
    const val META_MANIFIESTO = "edu.ejemplo.contrato.MANIFIESTO"
    const val LIMITE_LOCAL_MS = 3_000L
    val CODIGOS = setOf(
        "MANIFIESTO_INVALIDO", "VERSION_INCOMPATIBLE", "NO_APROBADO", "AMBITO_NO_DECLARADO", "SIN_CONSENTIMIENTO",
        "SIN_CONEXION", "TIEMPO_AGOTADO", "SERVICIO_NO_DISPONIBLE", "NUCLEO_NO_DISPONIBLE", "NO_ENCONTRADO",
        "ERROR_INTERNO", "EVENTO_NO_DECLARADO", "DATOS_INVALIDOS",
    )
    val AMBITOS = setOf("identidad.basica", "identidad.token", "aula.cursos.leer", "aula.tareas.leer")
}

/** Registro visible de todo lo que pasa: es el resultado de la prueba. */
object Bitacora {
    private val _lineas = MutableStateFlow<List<String>>(emptyList())
    val lineas: StateFlow<List<String>> = _lineas
    private val inicio = SystemClock.elapsedRealtime()

    fun info(texto: String) = agregar("✓ $texto")
    fun violacion(texto: String) = agregar("✗ CONTRATO: $texto")

    private fun agregar(texto: String) {
        val t = (SystemClock.elapsedRealtime() - inicio) / 1000.0
        _lineas.value = (listOf("[%.1f s] %s".format(t, texto)) + _lineas.value).take(300)
    }
}

/** Consentimientos de la sesión de prueba (en memoria). */
object Consentimientos {
    private val decisiones = ConcurrentHashMap<String, Boolean>()
    fun decision(paquete: String, ambito: String): Boolean? = decisiones["$paquete|$ambito"]
    fun guardar(paquete: String, ambito: String, concedido: Boolean) { decisiones["$paquete|$ambito"] = concedido }
    fun olvidarTodo() = decisiones.clear()
}

data class ServicioDescubierto(val paquete: String, val componente: String, val manifiesto: JsonObject?, val problemas: List<String>)

private val json = Json { ignoreUnknownKeys = true }

/** Descubre los servicios instalados igual que el núcleo (acción + metadato) y revisa su manifiesto. */
fun descubrir(contexto: Context): List<ServicioDescubierto> {
    val pm = contexto.packageManager
    val encontrados = pm.queryIntentServices(Intent(Contrato.ACCION_SERVICIO), PackageManager.GET_META_DATA)
    return encontrados.mapNotNull { r ->
        val info = r.serviceInfo ?: return@mapNotNull null
        val componente = "${info.packageName}/${info.name}"
        val recurso = info.metaData?.getInt(Contrato.META_MANIFIESTO, 0) ?: 0
        if (recurso == 0) {
            return@mapNotNull ServicioDescubierto(info.packageName, componente, null, listOf("falta el metadato ${Contrato.META_MANIFIESTO}"))
        }
        val texto = runCatching {
            pm.getResourcesForApplication(info.applicationInfo).openRawResource(recurso).bufferedReader().use { it.readText() }
        }.getOrNull()
        val m = texto?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
        ServicioDescubierto(info.packageName, componente, m, revisar(info.packageName, m))
    }.sortedBy { it.paquete }
}

/** Revisión básica del manifiesto; la validación completa se hace con kit/validar_manifiesto.py. */
fun revisar(paquete: String, m: JsonObject?): List<String> {
    if (m == null) return listOf("el manifiesto no es JSON válido")
    val p = mutableListOf<String>()
    fun texto(clave: String) = runCatching { m[clave]?.jsonPrimitive?.content }.getOrNull()
    listOf("contract_version", "id", "nombre", "version").forEach { if (texto(it) == null) p += "falta \"$it\"" }
    if (texto("id") != null && texto("id") != paquete) p += "\"id\" (${texto("id")}) no coincide con el paquete"
    val mayor = texto("contract_version")?.substringBefore('.')
    if (mayor != null && mayor != Contrato.VERSION.substringBefore('.')) p += "versión de contrato incompatible"
    if (m["publicador"] == null) p += "falta \"publicador\""
    val puntos = runCatching { m["puntos_de_extension"]!!.jsonArray }.getOrNull()
    if (puntos == null || puntos.isEmpty()) p += "no declara puntos de extensión"
    ambitosDeclarados(m).filter { it !in Contrato.AMBITOS }.forEach { p += "ámbito desconocido: $it" }
    return p
}

fun ambitosDeclarados(m: JsonObject?): List<String> = runCatching {
    m!!["ambitos"]!!.jsonArray.map { it.jsonObject["ambito"]!!.jsonPrimitive.content }
}.getOrDefault(emptyList())

fun motivoDe(m: JsonObject?, ambito: String): String? = runCatching {
    m!!["ambitos"]!!.jsonArray.map { it.jsonObject }.first { it["ambito"]!!.jsonPrimitive.content == ambito }["motivo"]!!.jsonPrimitive.content
}.getOrNull()

fun eventosDeclarados(m: JsonObject?, tipo: String): List<String> = runCatching {
    m!!["eventos"]!!.jsonObject[tipo]!!.jsonArray.map { it.jsonPrimitive.content }
}.getOrDefault(emptyList())

/** Datos ficticios con la forma de contrato/ambitos/<ambito>.schema.json. */
fun datosFicticios(ambito: String, paquete: String, referencia: String?): String? = when (ambito) {
    "identidad.basica" -> buildJsonObject {
        put("id_seudonimo", "0".repeat(56) + paquete.hashCode().toUInt().toString(16).padStart(8, '0'))
        put("nombre", "Estudiante de prueba")
    }.toString()
    // No es un JWT válido: el servidor del servicio debe rechazarlo (sirve para probar ese camino).
    "identidad.token" -> buildJsonObject { put("token", "token-de-prueba-no-valido"); put("tipo", "Bearer"); put("expira_en", 300) }.toString()
    "aula.cursos.leer" -> buildJsonObject {
        put("cursos", buildJsonArray { add(buildJsonObject { put("id", "C-00"); put("nombre", "Curso de prueba") }) })
    }.toString()
    "aula.tareas.leer" -> buildJsonObject {
        put("tareas", buildJsonArray {
            add(buildJsonObject {
                put("id", referencia ?: "T-000"); put("titulo", "Tarea de prueba"); put("entrega", "2030-01-15"); put("curso", "Curso de prueba")
            })
        })
    }.toString()
    else -> null
}
