package edu.ejemplo.lineabase.alquilaya

import android.content.Context
import edu.ejemplo.lineabase.core.Institucion
import edu.ejemplo.lineabase.core.ModoDePrueba
import edu.ejemplo.lineabase.core.Tarjeta
import edu.ejemplo.lineabase.core.jsonLineaBase
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class Cuarto(val id: String, val titulo: String, val direccion: String, val precio: Int, val publicado: String)

@Serializable
private data class Cuartos(val cuartos: List<Cuarto>)

@Serializable
data class Visita(@SerialName("visita_id") val visitaId: String, val fecha: String, val hora: String, val direccion: String)

sealed interface Resultado<out T> {
    data class Ok<T>(val valor: T) : Resultado<T>
    data object SinConexion : Resultado<Nothing>
    data object NoAutorizado : Resultado<Nothing>
}

/**
 * Módulo AlquilaYa (Anexo H, Tabla H.3). Al agendar una visita avisa a quien :app haya conectado
 * en [alAgendar]: en la línea base, la comunicación con Calendario es una llamada entre módulos
 * que :app cablea en el código.
 */
class AlquilaYa(contexto: Context, private val institucion: Institucion, private val urlServidor: String) {
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    private val prefs = contexto.getSharedPreferences("alquilaya", Context.MODE_PRIVATE)

    var alAgendar: (Visita) -> Unit = {}

    suspend fun estado(): String {
        ModoDePrueba.aplicar(MODULO)
        return "OK"
    }

    fun cuartos(): Resultado<List<Cuarto>> = try {
        ModoDePrueba.comprobarRed(MODULO)
        http.newCall(Request.Builder().url(urlServidor + "cuartos").build()).execute().use { r ->
            if (!r.isSuccessful) {
                Resultado.SinConexion
            } else {
                val lista = jsonLineaBase.decodeFromString(Cuartos.serializer(), r.body!!.string()).cuartos
                prefs.edit().putInt("cantidad", lista.size).putBoolean("hay_datos", true).apply()
                Resultado.Ok(lista)
            }
        }
    } catch (e: IOException) {
        Resultado.SinConexion
    }

    /** Token de la institución con audiencia AlquilaYa → servidor de AlquilaYa → aviso a Calendario. */
    fun agendar(cuartoId: String, fecha: String, hora: String): Resultado<Visita> {
        val token = institucion.tokenPara(ID_SERVICIO) ?: return Resultado.NoAutorizado
        val r = try {
            ModoDePrueba.comprobarRed(MODULO)
            val cuerpo = buildJsonObject {
                put("cuarto_id", cuartoId)
                put("fecha", fecha)
                put("hora", hora)
            }.toString().toRequestBody("application/json".toMediaType())
            http.newCall(
                Request.Builder().url(urlServidor + "visitas").header("Authorization", "Bearer $token").post(cuerpo).build(),
            ).execute().use { resp ->
                when {
                    resp.code == 401 || resp.code == 403 -> Resultado.NoAutorizado
                    !resp.isSuccessful -> Resultado.SinConexion
                    else -> Resultado.Ok(jsonLineaBase.decodeFromString(Visita.serializer(), resp.body!!.string()))
                }
            }
        } catch (e: IOException) {
            Resultado.SinConexion
        }
        if (r is Resultado.Ok) alAgendar(r.valor)
        return r
    }

    fun tarjeta(): Tarjeta {
        val texto = if (!prefs.getBoolean("hay_datos", false)) "Busca cuarto cerca de tu universidad."
        else "${prefs.getInt("cantidad", 0)} cuartos disponibles."
        return Tarjeta("Cuartos nuevos", texto)
    }

    companion object {
        const val MODULO = "alquilaya"
        const val ID_SERVICIO = "pe.alquilaya.servicio"
    }
}
