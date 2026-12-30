package edu.ejemplo.nucleo.registro

import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.File

class ValidadorManifiestoTest {

    companion object {
        private val contrato = File("../../contrato")
        private val esquema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
            .getSchema(File(contrato, "manifiesto.schema.json").readText())
        private val mapper = ObjectMapper()

        private fun ejemplo(nombre: String) = File(contrato, "ejemplos/$nombre.json").readText()

        private val base = ejemplo("calendario")

        @JvmStatic
        fun casos(): List<Pair<String, String>> = listOf(
            "biblioteca" to ejemplo("biblioteca"),
            "calendario" to ejemplo("calendario"),
            "alquilaya" to ejemplo("alquilaya"),
            "id inválido" to base.replace("edu.ejemplo.servicio.calendario", "Calendario"),
            "versión inválida" to base.replace("\"1.0.0\"", "\"1.0\""),
            "tipo de publicador no permitido" to base.replace("\"institucional\"", "\"gobierno\""),
            "ámbito desconocido" to base.replace("aula.tareas.leer", "aula.notas.leer"),
            "contexto no permitido" to base.replace("\"aula.tarea\"", "\"aula.nota\""),
            "campo adicional" to base.replace("\"nombre\": \"Calendario académico\"", "\"nombre\": \"Calendario académico\", \"extra\": 1"),
            "motivo demasiado corto" to base.replace("Agregar la fecha de entrega de tu tarea al calendario", "Ok"),
            "evento mal formado" to base.replace("aula.tarea.creada", "TareaCreada"),
            "sin puntos de extensión" to """{"contract_version":"0.2","id":"a.b","nombre":"X","version":"1.0.0","publicador":{"nombre":"P","tipo":"estudiante"},"puntos_de_extension":[],"red":{"requiere_internet":false}}""",
            "menú sin activity" to """{"contract_version":"0.2","id":"a.b","nombre":"X","version":"1.0.0","publicador":{"nombre":"P","tipo":"estudiante"},"puntos_de_extension":[{"tipo":"menu","titulo":"X"}],"red":{"requiere_internet":false}}""",
        )
    }

    /** El validador en Kotlin y el esquema JSON del contrato deben dar el mismo veredicto. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    fun `coincide con el esquema del contrato`(caso: Pair<String, String>) {
        val (_, json) = caso
        val segunEsquema = esquema.validate(mapper.readTree(json)).isEmpty()
        val segunKotlin = ValidadorManifiesto.validar(json) is ValidadorManifiesto.Resultado.Valido
        assertEquals(segunEsquema, segunKotlin, "esquema=$segunEsquema, kotlin=$segunKotlin")
    }

    @org.junit.jupiter.api.Test
    fun `los tres manifiestos de la muestra son validos`() {
        listOf("biblioteca", "calendario", "alquilaya").forEach {
            assertTrue(ValidadorManifiesto.validar(ejemplo(it)) is ValidadorManifiesto.Resultado.Valido, it)
        }
    }
}
