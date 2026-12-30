package edu.ejemplo.nucleo.eventos

import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Respuesta
import edu.ejemplo.nucleo.registro.AlmacenDeCatalogo
import edu.ejemplo.nucleo.registro.Registro
import edu.ejemplo.nucleo.registro.ServicioInstalado
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class BusDeEventosTest {
    private val h1 = "AA:" + List(31) { "01" }.joinToString(":")
    private val h2 = "BB:" + List(31) { "02" }.joinToString(":")
    private fun m(n: String) = File("../../contrato/ejemplos/$n.json").readText()

    private val registro = Registro(
        {
            listOf(
                ServicioInstalado("edu.ejemplo.servicio.biblioteca", "b/.S", m("biblioteca"), setOf(h1)),
                ServicioInstalado("edu.ejemplo.servicio.calendario", "c/.S", m("calendario"), setOf(h1)),
                ServicioInstalado("pe.alquilaya.servicio", "a/.S", m("alquilaya"), setOf(h2)),
            )
        },
        {
            """{"version":1,"actualizado":"2026-10-16T00:00:00Z","servicios":[
            {"paquete":"edu.ejemplo.servicio.biblioteca","huellas_sha256":["$h1"],"estado":"aprobado"},
            {"paquete":"edu.ejemplo.servicio.calendario","huellas_sha256":["$h1"],"estado":"aprobado"},
            {"paquete":"pe.alquilaya.servicio","huellas_sha256":["$h2"],"estado":"aprobado"}]}"""
        },
        object : AlmacenDeCatalogo { override fun guardar(json: String) {}; override fun leer(): String? = null },
    ).also { it.descubrir() }

    private val entregas = mutableListOf<Entrega>()
    private val bus = BusDeEventos(registro, { entregas += it })
    private val visita = """{"fecha":"2026-11-05","hora":"16:00","direccion":"Jr. Ejemplo 123"}"""

    @Test
    fun `AlquilaYa publica y solo Calendario lo recibe (RA3)`() {
        val r = bus.publicar("pe.alquilaya.servicio", setOf(h2), "alquilaya.visita.agendada", visita)
        assertEquals(Respuesta.Ok(), r)
        assertEquals(listOf("edu.ejemplo.servicio.calendario"), entregas.map { it.paquete })
    }

    @Test
    fun `no se puede publicar un evento no declarado`() {
        val r = bus.publicar("edu.ejemplo.servicio.biblioteca", setOf(h1), "alquilaya.visita.agendada", visita)
        assertEquals(Respuesta.Error(CodigoError.EVENTO_NO_DECLARADO), r)
        assertTrue(entregas.isEmpty())
    }

    @Test
    fun `un servicio no aprobado no puede publicar`() {
        val r = bus.publicar("pe.alquilaya.servicio", setOf(h1), "alquilaya.visita.agendada", visita)
        assertEquals(Respuesta.Error(CodigoError.NO_APROBADO), r)
    }

    @Test
    fun `el núcleo publica tareas nuevas a los suscritos`() {
        bus.publicarDelNucleo("aula.tarea.creada", """{"id":"T-9","titulo":"Ensayo","entrega":"2026-11-10"}""")
        assertEquals(listOf("edu.ejemplo.servicio.calendario"), entregas.map { it.paquete })
    }

    @Test
    fun `datos que no son un objeto JSON se rechazan`() {
        val r = bus.publicar("pe.alquilaya.servicio", setOf(h2), "alquilaya.visita.agendada", "no es json")
        assertEquals(Respuesta.Error(CodigoError.DATOS_INVALIDOS), r)
        assertTrue(entregas.isEmpty())
    }

    @Test
    fun `datos que no cumplen el esquema del evento se rechazan y no se entregan (contrato §7)`() {
        val invalidos = listOf(
            """{"fecha":"2026-11-05","hora":"16:00"}""",                                       // falta direccion
            """{"fecha":"05/11/2026","hora":"16:00","direccion":"Jr. Ejemplo 123"}""",        // formato date
            """{"fecha":"2026-11-05","hora":"4 pm","direccion":"Jr. Ejemplo 123"}""",         // pattern de hora
            """{"fecha":"2026-11-05","hora":"16:00","direccion":123}""",                      // tipo
            """{"fecha":"2026-11-05","hora":"16:00","direccion":"Jr. Ejemplo 123","dni":"1"}""", // campo extra
        )
        invalidos.forEach { datos ->
            val r = bus.publicar("pe.alquilaya.servicio", setOf(h2), "alquilaya.visita.agendada", datos)
            assertEquals(Respuesta.Error(CodigoError.DATOS_INVALIDOS), r, datos)
        }
        assertTrue(entregas.isEmpty())
    }

    @Test
    fun `el rechazo queda en la bitácora sin los valores de los datos`() {
        val registros = mutableListOf<Pair<String, Map<String, Any?>>>()
        val b = BusDeEventos(registro, { entregas += it }, { e, d -> registros += e to d })
        b.publicar("pe.alquilaya.servicio", setOf(h2), "alquilaya.visita.agendada", """{"fecha":"2026-11-05","hora":"16:00","direccion":"Av. Privada 99","x":"secreto"}""")
        val (evento, datos) = registros.single()
        assertEquals("evento_rechazado", evento)
        assertTrue(datos.values.none { it.toString().contains("Privada") || it.toString().contains("secreto") }, datos.toString())
    }

    @Test
    fun `el núcleo tampoco reparte un evento propio con datos inválidos`() {
        val r = bus.publicarDelNucleo("aula.tarea.creada", """{"id":"T-9","titulo":"Ensayo"}""")
        assertEquals(Respuesta.Error(CodigoError.DATOS_INVALIDOS), r)
        assertTrue(entregas.isEmpty())
    }
}
