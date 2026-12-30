package edu.ejemplo.servicio.biblioteca

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import edu.ejemplo.servicio.biblioteca.contrato.ModoDePrueba

@Serializable
data class Prestamo(val titulo: String, val vence: String)

@Serializable
private data class Prestamos(val prestamos: List<Prestamo>)

private val json = Json { ignoreUnknownKeys = true }

/** Servidor propio del servicio (simulado en el VPS). Cada servicio habla con su servidor (RA4). */
object ClienteBiblioteca {
    private val http = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

    /** null si no hay conexión. */
    fun prestamos(idSeudonimo: String): List<Prestamo>? = try {
        ModoDePrueba.comprobarRed()
        val pedido = Request.Builder().url(BuildConfig.URL_SERVIDOR + "prestamos/" + idSeudonimo).build()
        http.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) null else json.decodeFromString(Prestamos.serializer(), r.body!!.string()).prestamos
        }
    } catch (e: IOException) {
        null
    }
}

fun Prestamo.vencePronto(hoy: LocalDate = LocalDate.now()): Boolean =
    runCatching { !LocalDate.parse(vence).isAfter(hoy.plusDays(3)) }.getOrDefault(false)

/** Datos guardados para responder la tarjeta sin red. */
class CacheBiblioteca(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("biblioteca", Context.MODE_PRIVATE)

    fun guardar(prestamos: List<Prestamo>) =
        prefs.edit().putInt("por_vencer", prestamos.count { it.vencePronto() }).putBoolean("hay_datos", true).apply()

    fun tarjetaJson(): String {
        val texto = if (!prefs.getBoolean("hay_datos", false)) {
            "Abre Biblioteca para ver tus préstamos."
        } else {
            when (val n = prefs.getInt("por_vencer", 0)) {
                0 -> "No tienes préstamos por vencer."
                1 -> "1 préstamo vence en los próximos 3 días."
                else -> "$n préstamos vencen en los próximos 3 días."
            }
        }
        return buildJsonObject {
            put("titulo", "Préstamos por vencer")
            put("texto", texto)
        }.toString()
    }
}
