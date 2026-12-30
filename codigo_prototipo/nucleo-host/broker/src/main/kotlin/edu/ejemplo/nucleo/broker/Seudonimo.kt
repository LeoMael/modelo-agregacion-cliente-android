package edu.ejemplo.nucleo.broker

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Identificador seudónimo por servicio (ADR-006, T6; contrato §9):
 * HMAC-SHA256(clave de seudónimos, id_estudiante + ":" + id_servicio) en hexadecimal.
 * Dos servicios reciben identificadores distintos para el mismo estudiante.
 */
object Seudonimo {
    fun calcular(clave: ByteArray, idEstudiante: String, idServicio: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(clave, "HmacSHA256"))
        val resumen = mac.doFinal("$idEstudiante:$idServicio".toByteArray(Charsets.UTF_8))
        return resumen.joinToString("") { "%02x".format(it) }
    }
}
