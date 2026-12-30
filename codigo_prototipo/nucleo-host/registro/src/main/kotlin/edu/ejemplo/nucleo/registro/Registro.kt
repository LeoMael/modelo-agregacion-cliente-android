package edu.ejemplo.nucleo.registro

import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Manifiesto
import edu.ejemplo.nucleo.protocolo.Version

/** Estados de un servicio desde el punto de vista del núcleo (Figura del ciclo de vida, Cap. IV). */
enum class EstadoServicio { REGISTRADO, ACTIVO, NO_DISPONIBLE, RECHAZADO }

data class ServicioRegistrado(
    val paquete: String,
    val componente: String,
    val manifiesto: Manifiesto,
    val huellas: Set<String>,
    val estado: EstadoServicio,
)

data class ServicioRechazado(val paquete: String, val motivo: CodigoError, val detalle: List<String> = emptyList())

/**
 * E3. Registro y descubrimiento. No conoce a ningún servicio concreto (RA1):
 * todo lo que sabe de ellos sale de la plataforma, de su manifiesto y del catálogo (RA2).
 */
class Registro(
    private val fuente: FuenteDeServicios,
    private val fuenteCatalogo: FuenteDeCatalogo,
    private val almacenCatalogo: AlmacenDeCatalogo,
    private val bitacora: Bitacora = Bitacora { _, _ -> },
    /**
     * Se llama con cada servicio que deja de estar registrado entre dos descubrimientos
     * (desinstalado, deshabilitado, suspendido en el catálogo o ya no válido). El núcleo lo usa
     * para cerrar sus conexiones e invalidar sus consentimientos (ADR-007, punto 5).
     */
    private val alRetirar: (String) -> Unit = {},
) {
    @Volatile private var registrados: Map<String, ServicioRegistrado> = emptyMap()
    @Volatile private var rechazados: List<ServicioRechazado> = emptyList()

    fun registrados(): List<ServicioRegistrado> = registrados.values.sortedBy { it.manifiesto.nombre }
    fun rechazados(): List<ServicioRechazado> = rechazados
    fun buscar(paquete: String): ServicioRegistrado? = registrados[paquete]

    /** Descubre los servicios instalados y vuelve a calcular el registro completo. */
    @Synchronized
    fun descubrir(): List<ServicioRegistrado> {
        bitacora.registrar("descubrimiento_inicio", emptyMap())
        val catalogo = obtenerCatalogo()
        val nuevos = mutableMapOf<String, ServicioRegistrado>()
        val fuera = mutableListOf<ServicioRechazado>()

        for (s in fuente.instalados()) {
            val json = s.manifiestoJson
            if (json == null) {
                fuera += ServicioRechazado(s.paquete, CodigoError.MANIFIESTO_INVALIDO, listOf("no se pudo leer el manifiesto"))
                continue
            }
            val m = when (val r = ValidadorManifiesto.validar(json)) {
                is ValidadorManifiesto.Resultado.Invalido -> {
                    fuera += ServicioRechazado(s.paquete, CodigoError.MANIFIESTO_INVALIDO, r.motivos); continue
                }
                is ValidadorManifiesto.Resultado.Valido -> r.manifiesto
            }
            if (m.id != s.paquete) {
                fuera += ServicioRechazado(s.paquete, CodigoError.MANIFIESTO_INVALIDO, listOf("el id del manifiesto no coincide con el paquete")); continue
            }
            if (!Version.compatible(m.versionContrato)) {
                fuera += ServicioRechazado(s.paquete, CodigoError.VERSION_INCOMPATIBLE); continue
            }
            if (catalogo == null || !catalogo.aprueba(s.paquete, s.huellas)) {
                fuera += ServicioRechazado(s.paquete, CodigoError.NO_APROBADO); continue
            }
            val anterior = registrados[s.paquete]
            nuevos[s.paquete] = ServicioRegistrado(
                paquete = s.paquete,
                componente = s.componente,
                manifiesto = m,
                huellas = s.huellas,
                estado = anterior?.estado ?: EstadoServicio.REGISTRADO,
            )
        }
        val retirados = registrados.keys - nuevos.keys
        registrados = nuevos
        rechazados = fuera
        retirados.forEach(alRetirar)
        bitacora.registrar(
            "descubrimiento_fin",
            mapOf(
                "registrados" to nuevos.size,
                "rechazados" to fuera.size,
                "retirados" to retirados.size,
                // Solo nombres de paquete (no son datos personales): permiten medir incorporar y retirar.
                "paquetes" to nuevos.keys.sorted().joinToString(","),
                "rechazos" to fuera.joinToString(",") { "${it.paquete}:${it.motivo}" },
            ),
        )
        return registrados()
    }

    /** Cambia el estado de un servicio ya registrado (lo usa el ciclo de vida, E4). */
    fun marcar(paquete: String, estado: EstadoServicio) {
        val actual = registrados[paquete] ?: return
        registrados = registrados + (paquete to actual.copy(estado = estado))
    }

    /** ¿El paquete y su huella actual están aprobados? Se usa en cada mensaje recibido. */
    fun estaAprobado(paquete: String, huellas: Set<String>): Boolean {
        val r = registrados[paquete] ?: return false
        return r.huellas.map(::normalizarHuella).toSet().intersect(huellas.map(::normalizarHuella).toSet()).isNotEmpty()
    }

    private fun obtenerCatalogo(): Catalogo? {
        val descargado = fuenteCatalogo.descargar()
        if (descargado != null) {
            val c = runCatching { Catalogo.desdeJson(descargado) }.getOrNull()
            if (c != null) {
                almacenCatalogo.guardar(descargado)
                return c
            }
        }
        // Sin conexión o catálogo corrupto: última copia válida (ADR-007, punto 5).
        return almacenCatalogo.leer()?.let { runCatching { Catalogo.desdeJson(it) }.getOrNull() }
    }
}
