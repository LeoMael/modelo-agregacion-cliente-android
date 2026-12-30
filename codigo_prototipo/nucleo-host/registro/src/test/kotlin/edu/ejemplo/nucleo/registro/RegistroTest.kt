package edu.ejemplo.nucleo.registro

import edu.ejemplo.nucleo.protocolo.CodigoError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class RegistroTest {

    private val contrato = File("../../contrato")
    private fun manifiesto(n: String) = File(contrato, "ejemplos/$n.json").readText()

    private val huellaInstitucion = "AA:" + List(31) { "01" }.joinToString(":")
    private val huellaTercero = "BB:" + List(31) { "02" }.joinToString(":")

    private val catalogo = """
        {"version":1,"actualizado":"2026-10-16T00:00:00Z","servicios":[
          {"paquete":"edu.ejemplo.servicio.biblioteca","huellas_sha256":["$huellaInstitucion"],"estado":"aprobado"},
          {"paquete":"edu.ejemplo.servicio.calendario","huellas_sha256":["$huellaInstitucion"],"estado":"aprobado"},
          {"paquete":"pe.alquilaya.servicio","huellas_sha256":["$huellaTercero"],"estado":"aprobado"}
        ]}
    """.trimIndent()

    private class Almacen : AlmacenDeCatalogo {
        var copia: String? = null
        override fun guardar(json: String) { copia = json }
        override fun leer(): String? = copia
    }

    private fun instalado(paquete: String, archivo: String, huella: String) =
        ServicioInstalado(paquete, "$paquete/.contrato.ContratoService", manifiesto(archivo), setOf(huella))

    private val tres = listOf(
        instalado("edu.ejemplo.servicio.biblioteca", "biblioteca", huellaInstitucion),
        instalado("edu.ejemplo.servicio.calendario", "calendario", huellaInstitucion),
        instalado("pe.alquilaya.servicio", "alquilaya", huellaTercero),
    )

    @Test
    fun `registra los tres servicios aprobados`() {
        val r = Registro({ tres }, { catalogo }, Almacen())
        assertEquals(3, r.descubrir().size)
        assertTrue(r.rechazados().isEmpty())
    }

    @Test
    fun `rechaza un servicio con otra huella (suplantación)`() {
        val falso = instalado("pe.alquilaya.servicio", "alquilaya", huellaInstitucion)
        val r = Registro({ listOf(falso) }, { catalogo }, Almacen())
        assertTrue(r.descubrir().isEmpty())
        assertEquals(CodigoError.NO_APROBADO, r.rechazados().single().motivo)
    }

    @Test
    fun `rechaza un servicio que no figura en el catálogo`() {
        val otro = ServicioInstalado("org.otro.app", "org.otro.app/.S", manifiesto("biblioteca").replace("edu.ejemplo.servicio.biblioteca", "org.otro.app"), setOf(huellaTercero))
        val r = Registro({ listOf(otro) }, { catalogo }, Almacen())
        r.descubrir()
        assertEquals(CodigoError.NO_APROBADO, r.rechazados().single().motivo)
    }

    @Test
    fun `rechaza manifiestos inválidos y versiones incompatibles`() {
        val invalido = ServicioInstalado("edu.ejemplo.servicio.biblioteca", "x/.S", "{}", setOf(huellaInstitucion))
        val futuro = instalado("edu.ejemplo.servicio.calendario", "calendario", huellaInstitucion)
            .let { it.copy(manifiestoJson = it.manifiestoJson!!.replace("\"0.2\"", "\"1.0\"")) }
        val r = Registro({ listOf(invalido, futuro) }, { catalogo }, Almacen())
        r.descubrir()
        assertEquals(
            setOf(CodigoError.MANIFIESTO_INVALIDO, CodigoError.VERSION_INCOMPATIBLE),
            r.rechazados().map { it.motivo }.toSet(),
        )
    }

    @Test
    fun `sin conexión usa la última copia válida del catálogo`() {
        val almacen = Almacen()
        var enLinea = true
        val r = Registro({ tres }, { if (enLinea) catalogo else null }, almacen)
        r.descubrir()
        enLinea = false
        assertEquals(3, r.descubrir().size)
    }

    @Test
    fun `al desinstalar un servicio deja de estar registrado`() {
        var instalados = tres
        val r = Registro({ instalados }, { catalogo }, Almacen())
        r.descubrir()
        instalados = tres.drop(1)
        assertEquals(2, r.descubrir().size)
        assertFalse(r.estaAprobado("edu.ejemplo.servicio.biblioteca", setOf(huellaInstitucion)))
    }

    @Test
    fun `avisa de los servicios retirados, deshabilitados o suspendidos para invalidar sus consentimientos`() {
        var instalados = tres
        var cat = catalogo
        val retirados = mutableListOf<String>()
        val r = Registro({ instalados }, { cat }, Almacen(), alRetirar = { retirados += it })
        r.descubrir()
        assertTrue(retirados.isEmpty())

        // Desinstalado o deshabilitado: la plataforma deja de listarlo.
        instalados = tres.filter { it.paquete != "edu.ejemplo.servicio.biblioteca" }
        r.descubrir()
        assertEquals(listOf("edu.ejemplo.servicio.biblioteca"), retirados)

        // Suspendido en el catálogo: sigue instalado, pero ya no está registrado.
        cat = catalogo.replace("[\"$huellaTercero\"],\"estado\":\"aprobado\"", "[\"$huellaTercero\"],\"estado\":\"suspendido\"")
        r.descubrir()
        assertEquals(listOf("edu.ejemplo.servicio.biblioteca", "pe.alquilaya.servicio"), retirados)

        // Un descubrimiento sin cambios no vuelve a avisar.
        r.descubrir()
        assertEquals(2, retirados.size)
    }
}
