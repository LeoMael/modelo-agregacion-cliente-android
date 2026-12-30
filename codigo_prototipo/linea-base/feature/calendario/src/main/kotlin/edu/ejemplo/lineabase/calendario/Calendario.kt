package edu.ejemplo.lineabase.calendario

import android.content.Context
import edu.ejemplo.lineabase.core.Institucion
import edu.ejemplo.lineabase.core.ModoDePrueba
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class Entrada(val fecha: String, val hora: String?, val titulo: String, val origen: String)

/**
 * Módulo Calendario académico (Anexo H, Tabla H.2). En la línea base no hay eventos del contrato:
 * :app llama directamente a [agregarVisita] y [agregarTareaNueva] (comunicación entre módulos).
 */
class Calendario(contexto: Context, private val institucion: Institucion) {
    private val prefs = contexto.getSharedPreferences("calendario", Context.MODE_PRIVATE)
    private val serializador = ListSerializer(Entrada.serializer())

    suspend fun estado(): String {
        ModoDePrueba.aplicar(MODULO)
        return "OK"
    }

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

    /** Acción "Agregar al calendario" sobre una tarea del aula. Devuelve el mensaje para el estudiante. */
    fun agregarTarea(idTarea: String): String {
        val t = institucion.tarea(idTarea) ?: return "No se pudo obtener la tarea (sin conexión o no existe)."
        agregar(Entrada(t.entrega, null, "Entrega: ${t.titulo}", "Aula virtual"))
        return "Se agregó \"${t.titulo}\" al calendario (${t.entrega})."
    }

    fun agregarVisita(fecha: String, hora: String, direccion: String) =
        agregar(Entrada(fecha, hora, "Visita a cuarto: $direccion", "Alojamiento"))

    fun agregarTareaNueva(titulo: String, entrega: String) =
        agregar(Entrada(entrega, null, "Entrega: $titulo", "Aula virtual"))

    companion object {
        const val MODULO = "calendario"
    }
}
