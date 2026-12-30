package edu.ejemplo.servicio.calendario

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Una entrada del calendario. */
@Serializable
data class Entrada(val fecha: String, val hora: String?, val titulo: String, val origen: String)

/** Calendario guardado en el dispositivo: el servicio funciona sin conexión (manifiesto: requiere_internet = false). */
class AlmacenCalendario(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("calendario", Context.MODE_PRIVATE)
    private val serializador = ListSerializer(Entrada.serializer())

    @Synchronized
    fun todas(): List<Entrada> =
        prefs.getString("entradas", null)
            ?.let { runCatching { Json.decodeFromString(serializador, it) }.getOrNull() }
            .orEmpty()
            .sortedWith(compareBy({ it.fecha }, { it.hora ?: "" }))

    @Synchronized
    fun agregar(e: Entrada) {
        val actuales = todas()
        if (actuales.any { it.fecha == e.fecha && it.titulo == e.titulo }) return
        prefs.edit().putString("entradas", Json.encodeToString(serializador, actuales + e)).apply()
    }
}
