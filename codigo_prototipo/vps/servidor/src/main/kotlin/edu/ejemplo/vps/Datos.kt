package edu.ejemplo.vps

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Datos ficticios del entorno simulado (ningún dato real de estudiantes ni de instituciones). */
@Serializable
data class DatosSimulados(val estudiantes: List<Estudiante>, val cuartos: List<Cuarto>)

@Serializable
data class Estudiante(
    val id: String,
    val usuario: String,
    val clave: String,
    val nombre: String,
    val cursos: List<Curso>,
    val tareas: List<Tarea>,
    val prestamos: List<Prestamo>,
)

@Serializable data class Curso(val id: String, val nombre: String)

@Serializable
data class Tarea(val id: String, val titulo: String, val entrega: String, val curso: String, val descripcion: String? = null)

@Serializable data class Prestamo(val titulo: String, val vence: String)

@Serializable
data class Cuarto(val id: String, val titulo: String, val direccion: String, val precio: Int, val publicado: String)

val jsonServidor = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

fun cargarDatos(): DatosSimulados {
    val texto = object {}.javaClass.getResource("/datos.json")!!.readText()
    return jsonServidor.decodeFromString(DatosSimulados.serializer(), texto)
}

fun cargarCatalogo(ruta: String?): String =
    if (ruta != null) java.io.File(ruta).readText()
    else object {}.javaClass.getResource("/catalogo.json")!!.readText()
