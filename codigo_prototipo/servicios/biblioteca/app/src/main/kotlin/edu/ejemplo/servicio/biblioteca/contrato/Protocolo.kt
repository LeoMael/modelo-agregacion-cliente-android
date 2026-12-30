package edu.ejemplo.servicio.biblioteca.contrato

/** Constantes del contrato v0.2, copiadas de contrato/PROTOCOLO.md (no hay biblioteca compartida). */
object Protocolo {
    const val VERSION = "0.2"
    const val PAQUETE_NUCLEO = "edu.ejemplo.nucleo"
    const val ACCION_CAPACIDADES = "edu.ejemplo.nucleo.CAPACIDADES"
    const val ACCION_CONSENTIMIENTO = "edu.ejemplo.nucleo.CONSENTIMIENTO"
    const val TIEMPO_LIMITE_LOCAL_MS = 3_000L
    const val TIEMPO_LIMITE_RED_MS = 10_000L

    // Claves del Bundle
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

    const val OK = "OK"
    const val ERROR = "ERROR"
}
