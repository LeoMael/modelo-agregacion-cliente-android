package edu.ejemplo.lineabase.core

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Serializable
data class Tarea(val id: String, val titulo: String, val entrega: String, val curso: String, val descripcion: String? = null)

@Serializable
private data class Tareas(val tareas: List<Tarea>)

@Serializable
private data class RespuestaLogin(
    @SerialName("token_sesion") val tokenSesion: String,
    @SerialName("id_estudiante") val idEstudiante: String,
    val nombre: String,
    @SerialName("clave_seudonimos") val claveSeudonimos: String,
)

@Serializable
private data class RespuestaToken(val token: String)

data class Sesion(val token: String, val idEstudiante: String, val nombre: String, val claveSeudonimos: ByteArray)

val jsonLineaBase = Json { ignoreUnknownKeys = true }

/**
 * Sistemas de la institución (mismo servidor simulado que el modelo): inicio de sesión, aula
 * virtual y emisión de tokens. En la línea base, los módulos de funcionalidad reciben esta clase
 * directamente: no hay ámbitos, consentimientos ni intermediario (integración convencional).
 */
class Institucion(contexto: Context, private val urlBase: String) {
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    private val prefs = contexto.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    @Volatile
    var sesion: Sesion? = restaurar()
        private set

    fun iniciarSesion(usuario: String, clave: String): Result<Sesion> = runCatching {
        val cuerpo = buildJsonObject { put("usuario", usuario); put("clave", clave) }.toString()
        val r = http.newCall(Request.Builder().url(urlBase + "auth/login").post(cuerpo.toRequestBody(JSON)).build()).execute()
        r.use {
            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
            val d = jsonLineaBase.decodeFromString(RespuestaLogin.serializer(), it.body!!.string())
            Sesion(d.tokenSesion, d.idEstudiante, d.nombre, Base64.getDecoder().decode(d.claveSeudonimos))
        }
    }.onSuccess { s ->
        sesion = s
        prefs.edit()
            .putString("token", s.token).putString("id", s.idEstudiante).putString("nombre", s.nombre)
            .putString("clave", Base64.getEncoder().encodeToString(s.claveSeudonimos))
            .apply()
    }

    fun cerrarSesion() {
        sesion = null
        prefs.edit().clear().apply()
    }

    /** null si no hay sesión o no hay conexión. */
    fun tareas(): List<Tarea>? = obtener("aula/tareas")?.let { jsonLineaBase.decodeFromString(Tareas.serializer(), it).tareas }

    fun tarea(id: String): Tarea? {
        if (!Regex("^[A-Za-z0-9_-]{1,64}$").matches(id)) return null
        return obtener("aula/tareas/$id")?.let { jsonLineaBase.decodeFromString(Tareas.serializer(), it).tareas.firstOrNull() }
    }

    /** Token con audiencia = servicio (mismo endpoint que usa el núcleo del modelo). */
    fun tokenPara(audiencia: String): String? {
        val s = sesion ?: return null
        val cuerpo = buildJsonObject { put("audiencia", audiencia) }.toString()
        return try {
            http.newCall(
                Request.Builder().url(urlBase + "identidad/token")
                    .header("Authorization", "Bearer ${s.token}")
                    .post(cuerpo.toRequestBody(JSON)).build(),
            ).execute().use { r ->
                if (!r.isSuccessful) null else jsonLineaBase.decodeFromString(RespuestaToken.serializer(), r.body!!.string()).token
            }
        } catch (e: IOException) {
            null
        }
    }

    /** Mismo identificador seudónimo que calcula el núcleo del modelo (contrato §9). */
    fun seudonimo(idServicio: String): String? {
        val s = sesion ?: return null
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(s.claveSeudonimos, "HmacSHA256")) }
        return mac.doFinal("${s.idEstudiante}:$idServicio".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun obtener(ruta: String): String? {
        val s = sesion ?: return null
        return try {
            http.newCall(Request.Builder().url(urlBase + ruta).header("Authorization", "Bearer ${s.token}").build())
                .execute().use { r -> if (r.isSuccessful) r.body!!.string() else null }
        } catch (e: IOException) {
            null
        }
    }

    private fun restaurar(): Sesion? {
        val token = prefs.getString("token", null) ?: return null
        return Sesion(
            token,
            prefs.getString("id", "")!!,
            prefs.getString("nombre", "")!!,
            Base64.getDecoder().decode(prefs.getString("clave", "")!!),
        )
    }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
