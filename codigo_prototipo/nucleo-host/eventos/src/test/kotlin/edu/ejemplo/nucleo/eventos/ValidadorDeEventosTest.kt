package edu.ejemplo.nucleo.eventos

import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SchemaValidatorsConfig
import com.networknt.schema.SpecVersion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File

class ValidadorDeEventosTest {

    companion object {
        private val carpeta = File("../../contrato/eventos")
        private val fabrica = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
        /** En 2020-12 «format» es solo una anotación salvo que se active: el núcleo sí lo exige. */
        private val config = SchemaValidatorsConfig.builder().formatAssertionsEnabled(true).build()
        private val mapper = ObjectMapper()
        private fun esquema(evento: String) = fabrica.getSchema(File(carpeta, "$evento.schema.json").readText(), config)

        private const val VISITA = "alquilaya.visita.agendada"
        private const val TAREA = "aula.tarea.creada"
        private const val V = """"fecha":"2026-11-05","hora":"16:00","direccion":"Jr. Ejemplo 123""""

        @JvmStatic
        fun casos(): List<Triple<String, String, String>> = listOf(
            Triple("visita válida", VISITA, "{$V}"),
            Triple("visita con dirección vacía", VISITA, """{"fecha":"2026-11-05","hora":"00:00","direccion":""}"""),
            Triple("visita sin hora", VISITA, """{"fecha":"2026-11-05","direccion":"x"}"""),
            Triple("visita con campo extra", VISITA, """{$V,"telefono":"999"}"""),
            Triple("fecha con barras", VISITA, """{"fecha":"05/11/2026","hora":"16:00","direccion":"x"}"""),
            Triple("fecha inexistente", VISITA, """{"fecha":"2026-02-30","hora":"16:00","direccion":"x"}"""),
            Triple("mes 13", VISITA, """{"fecha":"2026-13-01","hora":"16:00","direccion":"x"}"""),
            Triple("fecha con hora", VISITA, """{"fecha":"2026-11-05T10:00:00Z","hora":"16:00","direccion":"x"}"""),
            Triple("hora sin cero", VISITA, """{"fecha":"2026-11-05","hora":"9:00","direccion":"x"}"""),
            Triple("hora con segundos", VISITA, """{"fecha":"2026-11-05","hora":"16:00:00","direccion":"x"}"""),
            Triple("minutos 60", VISITA, """{"fecha":"2026-11-05","hora":"16:60","direccion":"x"}"""),
            Triple("hora 29:59 (la admite el patrón)", VISITA, """{"fecha":"2026-11-05","hora":"29:59","direccion":"x"}"""),
            Triple("dirección numérica", VISITA, """{"fecha":"2026-11-05","hora":"16:00","direccion":5}"""),
            Triple("dirección nula", VISITA, """{"fecha":"2026-11-05","hora":"16:00","direccion":null}"""),
            Triple("arreglo", VISITA, """[{$V}]"""),
            Triple("objeto vacío", VISITA, "{}"),
            Triple("tarea válida", TAREA, """{"id":"T-101","titulo":"Informe de laboratorio","entrega":"2026-11-03"}"""),
            Triple("tarea sin entrega", TAREA, """{"id":"T-101","titulo":"Informe"}"""),
            Triple("tarea con id numérico", TAREA, """{"id":101,"titulo":"Informe","entrega":"2026-11-03"}"""),
            Triple("tarea con fecha inválida", TAREA, """{"id":"T-1","titulo":"Informe","entrega":"mañana"}"""),
            Triple("tarea con curso (no permitido)", TAREA, """{"id":"T-1","titulo":"I","entrega":"2026-11-03","curso":"Física"}"""),
        )
    }

    /** El validador en Kotlin y el esquema JSON del contrato deben dar el mismo veredicto. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    fun `coincide con el esquema del contrato`(caso: Triple<String, String, String>) {
        val (_, evento, datos) = caso
        val segunEsquema = esquema(evento).validate(mapper.readTree(datos)).isEmpty()
        val segunKotlin = ValidadorDeEventos.esValido(evento, datos)
        assertEquals(segunEsquema, segunKotlin, "esquema=$segunEsquema, kotlin=$segunKotlin, motivos=${ValidadorDeEventos.validar(evento, datos)}")
    }

    /**
     * JSON Schema evalúa «pattern» con la sintaxis de ECMA-262, donde `$` es el final de la cadena.
     * El validador de pruebas usa las expresiones de Java, donde `$` también admite un salto de línea
     * final, por eso este caso queda fuera de la comparación: el núcleo aplica la regla de ECMA-262.
     */
    @Test
    fun `una hora con salto de línea final no cumple el patrón`() =
        assertFalse(ValidadorDeEventos.esValido(VISITA, """{"fecha":"2026-11-05","hora":"16:00\n","direccion":"x"}"""))

    @Test
    fun `cada esquema de eventos del contrato tiene su validador`() {
        val delContrato = carpeta.listFiles { f -> f.name.endsWith(".schema.json") }!!.map { it.name.removeSuffix(".schema.json") }.toSet()
        assertTrue(delContrato.isNotEmpty())
        assertEquals(delContrato, ValidadorDeEventos.definidos)
    }

    @Test
    fun `los datos que publican los servicios de la muestra son válidos`() {
        assertTrue(ValidadorDeEventos.esValido(VISITA, "{$V}"))
        assertTrue(ValidadorDeEventos.esValido(TAREA, """{"id":"T-201","titulo":"Práctica de límites","entrega":"2026-11-04"}"""))
    }

    @Test
    fun `un evento sin esquema en el contrato solo exige un objeto JSON`() {
        assertTrue(ValidadorDeEventos.esValido("otro.objeto.accion", """{"cualquier":1}"""))
        assertFalse(ValidadorDeEventos.esValido("otro.objeto.accion", "texto"))
        assertFalse(ValidadorDeEventos.esValido("otro.objeto.accion", null))
    }

    @Test
    fun `los motivos no contienen los valores`() {
        val motivos = ValidadorDeEventos.validar(VISITA, """{"fecha":"ayer","hora":"16:00","direccion":"Av. Privada 99","dni":"12345678"}""")
        assertEquals(2, motivos.size, motivos.toString())
        assertTrue(motivos.none { it.contains("ayer") || it.contains("Privada") || it.contains("12345678") })
    }
}
