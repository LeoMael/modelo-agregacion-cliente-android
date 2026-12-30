package pe.alquilaya.servicio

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
import java.util.concurrent.TimeUnit
import pe.alquilaya.servicio.contrato.ModoDePrueba

@Serializable
data class Cuarto(val id: String, val titulo: String, val direccion: String, val precio: Int, val publicado: String)

@Serializable
private data class Cuartos(val cuartos: List<Cuarto>)

@Serializable
data class Visita(
    @SerialName("visita_id") val visitaId: String,
    val fecha: String,
    val hora: String,
    val direccion: String,
)

private val json = Json { ignoreUnknownKeys = true }

/** Resultado de una llamada al servidor de AlquilaYa. */
sealed interface Resultado<out T> {
    data class Ok<T>(val valor: T) : Resultado<T>
    data object SinConexion : Resultado<Nothing>
    data object NoAutorizado : Resultado<Nothing>
}

/**
 * Servidor propio de AlquilaYa (simulado en el VPS). Para agendar una visita exige el token
 * del ámbito identidad.token, que verifica con la clave pública del servidor de autorización.
 */
object ClienteAlquilaYa {
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

    fun cuartos(): Resultado<List<Cuarto>> = try {
        ModoDePrueba.comprobarRed()
        http.newCall(Request.Builder().url(BuildConfig.URL_SERVIDOR + "cuartos").build()).execute().use { r ->
            if (!r.isSuccessful) Resultado.SinConexion
            else Resultado.Ok(json.decodeFromString(Cuartos.serializer(), r.body!!.string()).cuartos)
        }
    } catch (e: IOException) {
        Resultado.SinConexion
    }

    fun agendar(token: String, cuartoId: String, fecha: String, hora: String): Resultado<Visita> = try {
        ModoDePrueba.comprobarRed()
        val cuerpo = buildJsonObject {
            put("cuarto_id", cuartoId)
            put("fecha", fecha)
            put("hora", hora)
        }.toString().toRequestBody("application/json".toMediaType())
        val pedido = Request.Builder().url(BuildConfig.URL_SERVIDOR + "visitas")
            .header("Authorization", "Bearer $token")
            .post(cuerpo).build()
        http.newCall(pedido).execute().use { r ->
            when {
                r.code == 401 || r.code == 403 -> Resultado.NoAutorizado
                !r.isSuccessful -> Resultado.SinConexion
                else -> Resultado.Ok(json.decodeFromString(Visita.serializer(), r.body!!.string()))
            }
        }
    } catch (e: IOException) {
        Resultado.SinConexion
    }
}

/** Texto de la tarjeta, guardado para responder al núcleo sin red. */
class CacheAlquilaYa(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("alquilaya", Context.MODE_PRIVATE)

    fun guardar(cuartos: List<Cuarto>) = prefs.edit().putInt("cantidad", cuartos.size).putBoolean("hay_datos", true).apply()

    fun tarjetaJson(): String {
        val texto = if (!prefs.getBoolean("hay_datos", false)) "Busca cuarto cerca de tu universidad."
        else "${prefs.getInt("cantidad", 0)} cuartos disponibles."
        return buildJsonObject {
            put("titulo", "Cuartos nuevos")
            put("texto", texto)
        }.toString()
    }
}
