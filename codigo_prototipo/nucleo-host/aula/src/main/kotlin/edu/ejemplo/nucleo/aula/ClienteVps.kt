package edu.ejemplo.nucleo.aula

import edu.ejemplo.nucleo.broker.FuenteDeDatos
import edu.ejemplo.nucleo.broker.ProveedorDeSesion
import edu.ejemplo.nucleo.broker.ResultadoDatos
import edu.ejemplo.nucleo.broker.Sesion
import edu.ejemplo.nucleo.registro.FuenteDeCatalogo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Cliente del servidor simulado (VPS): inicio de sesión, catálogo, aula virtual y tokens.
 * Implementa los puertos del registro (catálogo) y del broker (datos y sesión).
 * Solo HTTPS en producción; la URL base se configura en la aplicación.
 */
class ClienteVps(
    private val base: HttpUrl,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS) // tiempo límite de red del contrato
        .build(),
) : FuenteDeDatos, FuenteDeCatalogo, ProveedorDeSesion {

    private val json = Json { ignoreUnknownKeys = true }
    private val tipoJson = "application/json".toMediaType()

    @Volatile private var sesion: Sesion? = null
    @Volatile private var tokenSesion: String? = null

    @Serializable
    private data class RespuestaLogin(
        @SerialName("token_sesion") val tokenSesion: String,
        @SerialName("id_estudiante") val idEstudiante: String,
        val nombre: String,
        @SerialName("clave_seudonimos") val claveSeudonimos: String,
    )

    /** Inicia sesión en el servidor de autorización simulado. */
    fun iniciarSesion(usuario: String, clave: String): Result<Sesion> = runCatching {
        val cuerpo = buildJsonObject { put("usuario", usuario); put("clave", clave) }.toString()
        val pedido = Request.Builder().url(base.resolve("auth/login")!!).post(cuerpo.toRequestBody(tipoJson)).build()
        http.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) throw IOException("inicio de sesión rechazado (${r.code})")
            val d = json.decodeFromString(RespuestaLogin.serializer(), r.body!!.string())
            tokenSesion = d.tokenSesion
            Sesion(d.idEstudiante, d.nombre, Base64.getDecoder().decode(d.claveSeudonimos)).also { sesion = it }
        }
    }

    fun cerrarSesion() { sesion = null; tokenSesion = null }

    /** Token de la sesión actual, para guardarlo en el almacenamiento privado del núcleo. */
    fun tokenActual(): String? = tokenSesion

    /** Restaura una sesión guardada (Android puede reiniciar el proceso del núcleo). */
    fun restaurarSesion(token: String, s: Sesion) { tokenSesion = token; sesion = s }

    override fun actual(): Sesion? = sesion

    override fun descargar(): String? = try {
        http.newCall(Request.Builder().url(base.resolve("catalogo.json")!!).build()).execute().use { r ->
            if (r.isSuccessful) r.body?.string() else null
        }
    } catch (e: IOException) {
        null
    }

    override fun cursos(): ResultadoDatos = obtener("aula/cursos")

    override fun tareas(referencia: String?): ResultadoDatos =
        if (referencia == null) obtener("aula/tareas") else obtener("aula/tareas/" + referencia.filter { it.isLetterOrDigit() || it == '-' })

    override fun token(audiencia: String): ResultadoDatos {
        val t = tokenSesion ?: return ResultadoDatos.SinConexion
        val cuerpo = buildJsonObject { put("audiencia", audiencia) }.toString()
        val pedido = Request.Builder().url(base.resolve("identidad/token")!!)
            .header("Authorization", "Bearer $t")
            .post(cuerpo.toRequestBody(tipoJson)).build()
        return ejecutar(pedido)
    }

    private fun obtener(ruta: String): ResultadoDatos {
        val t = tokenSesion ?: return ResultadoDatos.SinConexion
        return ejecutar(Request.Builder().url(base.resolve(ruta)!!).header("Authorization", "Bearer $t").build())
    }

    private fun ejecutar(pedido: Request): ResultadoDatos = try {
        http.newCall(pedido).execute().use { r ->
            when {
                r.isSuccessful -> ResultadoDatos.Ok(r.body!!.string())
                r.code == 404 -> ResultadoDatos.NoEncontrado
                else -> ResultadoDatos.SinConexion
            }
        }
    } catch (e: IOException) {
        ResultadoDatos.SinConexion
    }
}
