package edu.ejemplo.nucleo.protocolo

/** Nombres fijos del contrato v0.2 (contrato/PROTOCOLO.md, sección 1). */
object Contrato {
    const val VERSION = "0.2"
    const val PAQUETE_NUCLEO = "edu.ejemplo.nucleo"
    const val ACCION_SERVICIO = "edu.ejemplo.contrato.SERVICIO"
    const val META_MANIFIESTO = "edu.ejemplo.contrato.MANIFIESTO"
    const val ACCION_CAPACIDADES = "edu.ejemplo.nucleo.CAPACIDADES"
    const val ACCION_CONSENTIMIENTO = "edu.ejemplo.nucleo.CONSENTIMIENTO"

    /** Tiempos límite (ADR-006, T7). */
    const val TIEMPO_LIMITE_LOCAL_MS = 3_000L
    const val TIEMPO_LIMITE_RED_MS = 10_000L
}

/** Claves del Bundle (PROTOCOLO.md, sección 3). */
object Clave {
    const val OP = "op"
    const val ID_PEDIDO = "id_pedido"
    const val ESTADO = "estado"
    const val CODIGO = "codigo"
    const val REINTENTABLE = "reintentable"
    const val PEDIR_CONSENTIMIENTO = "pedir_consentimiento"
    const val DATOS = "datos"
    const val AMBITO = "ambito"
    const val REFERENCIA = "referencia"
    const val EVENTO = "evento"
    const val TARJETA = "tarjeta"
    const val CONTRACT_VERSION = "contract_version"
    const val CONTEXTO = "contexto"
}

/** Operaciones (PROTOCOLO.md, sección 4). */
enum class Operacion { ESTADO, OBTENER_TARJETA, EVENTO, PEDIR_AMBITO, PUBLICAR_EVENTO, SUSCRIBIR;

    companion object {
        fun desde(texto: String?): Operacion? = entries.firstOrNull { it.name == texto }
    }
}

const val ESTADO_OK = "OK"
const val ESTADO_ERROR = "ERROR"

/** Códigos de error (PROTOCOLO.md, sección 5) y si tiene sentido reintentar. */
enum class CodigoError(val reintentable: Boolean) {
    MANIFIESTO_INVALIDO(false),
    VERSION_INCOMPATIBLE(false),
    NO_APROBADO(false),
    AMBITO_NO_DECLARADO(false),
    EVENTO_NO_DECLARADO(false),
    /** Los datos de un evento no cumplen su esquema (contrato/eventos/<evento>.schema.json). */
    DATOS_INVALIDOS(false),
    SIN_CONSENTIMIENTO(true),
    SIN_CONEXION(true),
    TIEMPO_AGOTADO(true),
    SERVICIO_NO_DISPONIBLE(true),
    NUCLEO_NO_DISPONIBLE(true),
    NO_ENCONTRADO(false),
    ERROR_INTERNO(false),
}

/** Ámbitos que el núcleo puede entregar. */
enum class Ambito(val nombre: String, val requiereRed: Boolean) {
    IDENTIDAD_BASICA("identidad.basica", false),
    IDENTIDAD_TOKEN("identidad.token", true),
    AULA_CURSOS_LEER("aula.cursos.leer", true),
    AULA_TAREAS_LEER("aula.tareas.leer", true);

    companion object {
        fun desde(nombre: String?): Ambito? = entries.firstOrNull { it.nombre == nombre }
    }
}
