package edu.ejemplo.nucleo.registro

/**
 * Puertos que el registro necesita de la plataforma. En Android los implementa :app
 * (PackageManager, recursos, firma); en las pruebas, objetos simulados.
 */

/** Un componente instalado que declara la acción del contrato. */
data class ServicioInstalado(
    val paquete: String,
    val componente: String,
    /** Contenido del manifiesto del servicio, o null si no se pudo leer. */
    val manifiestoJson: String?,
    /** Huellas SHA-256 de los certificados de firma del paquete. */
    val huellas: Set<String>,
)

fun interface FuenteDeServicios {
    fun instalados(): List<ServicioInstalado>
}

/** Obtiene el catálogo vigente; devuelve null si no hay conexión. */
fun interface FuenteDeCatalogo {
    fun descargar(): String?
}

/** Guarda la última copia válida del catálogo (ADR-007, punto 5). */
interface AlmacenDeCatalogo {
    fun guardar(json: String)
    fun leer(): String?
}

/** Registro de mediciones (instrumento de la tesis). */
fun interface Bitacora {
    fun registrar(evento: String, atributos: Map<String, Any?>)
}
