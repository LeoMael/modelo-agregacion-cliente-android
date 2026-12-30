package edu.ejemplo.nucleo.protocolo

/**
 * Resultado de una operación del contrato, independiente de Android.
 * El adaptador de Android lo convierte en un Bundle (claves de [Clave]).
 */
sealed interface Respuesta {
    data class Ok(val datos: String? = null) : Respuesta
    data class Error(
        val codigo: CodigoError,
        val pedirConsentimiento: Boolean = false,
    ) : Respuesta {
        val reintentable: Boolean get() = codigo.reintentable
    }
}

/** Representación plana de la respuesta (lo que viaja en el Bundle). */
fun Respuesta.comoMapa(): Map<String, Any> = when (this) {
    is Respuesta.Ok -> buildMap {
        put(Clave.ESTADO, ESTADO_OK)
        datos?.let { put(Clave.DATOS, it) }
    }
    is Respuesta.Error -> mapOf(
        Clave.ESTADO to ESTADO_ERROR,
        Clave.CODIGO to codigo.name,
        Clave.REINTENTABLE to reintentable,
        Clave.PEDIR_CONSENTIMIENTO to pedirConsentimiento,
    )
}
