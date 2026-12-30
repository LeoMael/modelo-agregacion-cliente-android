package edu.ejemplo.nucleo.ciclovida

import edu.ejemplo.nucleo.registro.AlmacenDeCatalogo
import edu.ejemplo.nucleo.registro.EstadoServicio
import edu.ejemplo.nucleo.registro.Registro
import edu.ejemplo.nucleo.registro.ServicioInstalado
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

class SupervisorTest {
    private val h = "AA:" + List(31) { "01" }.joinToString(":")
    private fun m(n: String) = File("../../contrato/ejemplos/$n.json").readText()
    private val registro = Registro(
        {
            listOf(
                ServicioInstalado("edu.ejemplo.servicio.biblioteca", "b/.S", m("biblioteca"), setOf(h)),
                ServicioInstalado("edu.ejemplo.servicio.calendario", "c/.S", m("calendario"), setOf(h)),
            )
        },
        {
            """{"version":1,"actualizado":"2026-10-16T00:00:00Z","servicios":[
            {"paquete":"edu.ejemplo.servicio.biblioteca","huellas_sha256":["$h"],"estado":"aprobado"},
            {"paquete":"edu.ejemplo.servicio.calendario","huellas_sha256":["$h"],"estado":"aprobado"}]}"""
        },
        object : AlmacenDeCatalogo { override fun guardar(json: String) {}; override fun leer(): String? = null },
    ).also { it.descubrir() }

    @Test
    fun `el fallo de un servicio no cambia el estado de los demás (RA6)`() {
        val s = Supervisor(registro)
        s.conectado("edu.ejemplo.servicio.biblioteca")
        s.conectado("edu.ejemplo.servicio.calendario")
        s.fallo("edu.ejemplo.servicio.biblioteca", CausaDeFallo.PROCESO_TERMINADO)
        assertEquals(EstadoServicio.NO_DISPONIBLE, registro.buscar("edu.ejemplo.servicio.biblioteca")!!.estado)
        assertEquals(EstadoServicio.ACTIVO, registro.buscar("edu.ejemplo.servicio.calendario")!!.estado)
    }

    private val b = "edu.ejemplo.servicio.biblioteca"

    @Test
    fun `reintentos de reenlace con espera creciente y límite`() {
        val s = Supervisor(registro)
        s.fallo(b, CausaDeFallo.PROCESO_TERMINADO)
        val esperas = (1..4).map { s.programarReintento(b) }
        assertEquals(listOf(1_000L, 2_000L, 4_000L, null), esperas)
        s.conectado(b)
        assertEquals(1_000L, s.programarReintento(b))
    }

    @Test
    fun `las señales de fallo no consumen intentos (una caída llega como desconexión y binderDied)`() {
        val s = Supervisor(registro)
        repeat(5) { s.fallo(b, CausaDeFallo.DESCONEXION); s.fallo(b, CausaDeFallo.PROCESO_TERMINADO) }
        assertEquals(1_000L, s.esperaAntesDeReintentar(b))
        assertEquals(1_000L, s.programarReintento(b))
    }

    @Test
    fun `no se reintenta con un servicio que ya no está registrado`() =
        assertNull(Supervisor(registro).programarReintento("pe.alquilaya.servicio"))

    @Test
    fun `reiniciar devuelve los intentos (servicio retirado o abierto de nuevo)`() {
        val s = Supervisor(registro)
        repeat(3) { s.programarReintento(b) }
        assertNull(s.esperaAntesDeReintentar(b))
        s.reiniciar(b)
        assertEquals(1_000L, s.esperaAntesDeReintentar(b))
    }

    @Test
    fun `el reintento de un servicio no cambia los intentos de los demás`() {
        val s = Supervisor(registro)
        repeat(3) { s.programarReintento(b) }
        assertEquals(1_000L, s.programarReintento("edu.ejemplo.servicio.calendario"))
    }
}
