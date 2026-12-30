package edu.ejemplo.nucleo.broker

/** Decisión del estudiante sobre un ámbito para un servicio. */
enum class Decision { CONCEDIDO, NEGADO }

/** Guarda las decisiones de consentimiento (en Android, en el almacenamiento privado del núcleo). */
interface AlmacenDeConsentimientos {
    fun decision(servicio: String, ambito: String): Decision?
    fun guardar(servicio: String, ambito: String, decision: Decision)
    /** Al retirar un servicio se invalidan sus consentimientos (ADR-007, punto 5). */
    fun olvidar(servicio: String)
}

/** Sesión del estudiante en la aplicación base. */
data class Sesion(
    val idEstudiante: String,
    val nombre: String,
    /** Clave de seudónimos entregada por el servidor de autorización al iniciar sesión (contrato §9). */
    val claveSeudonimos: ByteArray,
)

fun interface ProveedorDeSesion {
    fun actual(): Sesion?
}

/** Datos que el núcleo obtiene del aula virtual o del servidor de autorización. */
interface FuenteDeDatos {
    /** JSON según contrato/ambitos/aula.cursos.leer.schema.json, o null sin conexión. */
    fun cursos(): ResultadoDatos
    /** JSON según contrato/ambitos/aula.tareas.leer.schema.json; con referencia, una sola tarea. */
    fun tareas(referencia: String?): ResultadoDatos
    /**
     * JSON según contrato/ambitos/identidad.token.schema.json para la audiencia indicada.
     * El servidor de autorización calcula el seudónimo (sub) con la misma regla; no confía en el núcleo.
     */
    fun token(audiencia: String): ResultadoDatos
}

sealed interface ResultadoDatos {
    data class Ok(val json: String) : ResultadoDatos
    data object SinConexion : ResultadoDatos
    data object NoEncontrado : ResultadoDatos
}
