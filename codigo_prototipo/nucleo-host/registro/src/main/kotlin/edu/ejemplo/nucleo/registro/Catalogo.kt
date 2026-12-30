package edu.ejemplo.nucleo.registro

import edu.ejemplo.nucleo.protocolo.jsonContrato
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Catálogo de servicios aprobados (contrato/catalogo.schema.json). */
@Serializable
data class Catalogo(
    val version: Int,
    val actualizado: String,
    val servicios: List<EntradaCatalogo>,
) {
    /** Aprobado = figura, está en estado "aprobado" y alguna de sus huellas coincide. */
    fun aprueba(paquete: String, huellasInstaladas: Set<String>): Boolean {
        val entrada = servicios.firstOrNull { it.paquete == paquete } ?: return false
        if (entrada.estado != "aprobado") return false
        val registradas = entrada.huellasSha256.map(::normalizarHuella).toSet()
        return huellasInstaladas.map(::normalizarHuella).any { it in registradas }
    }

    companion object {
        fun desdeJson(json: String): Catalogo = jsonContrato.decodeFromString(serializer(), json)
    }
}

@Serializable
data class EntradaCatalogo(
    val paquete: String,
    @SerialName("huellas_sha256") val huellasSha256: List<String>,
    val estado: String,
    val publicador: String? = null,
    @SerialName("nivel_identidad") val nivelIdentidad: String? = null,
)

/** Huella en mayúsculas con ":" entre bytes (formato de keytool y del catálogo). */
fun normalizarHuella(huella: String): String {
    val hex = huella.replace(":", "").uppercase()
    return hex.chunked(2).joinToString(":")
}

/** Convierte los bytes de un resumen SHA-256 al formato del catálogo. */
fun huellaDesdeBytes(sha256: ByteArray): String =
    sha256.joinToString(":") { "%02X".format(it) }
