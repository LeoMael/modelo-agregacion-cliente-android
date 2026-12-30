package edu.ejemplo.nucleo.eventos

import edu.ejemplo.nucleo.protocolo.jsonContrato
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Valida los datos de un evento con las mismas reglas que contrato/eventos/<evento>.schema.json
 * (contrato §7). Como el validador de manifiestos, se implementa en Kotlin para no cargar un
 * validador de JSON Schema en la aplicación: los esquemas del contrato solo usan objetos sin
 * campos adicionales, campos requeridos de tipo texto, el formato `date` y patrones. Una prueba
 * unitaria comprueba que ambos dan el mismo veredicto y que cada esquema del contrato tiene aquí
 * su equivalente.
 *
 * Los motivos nombran campos, nunca valores: se pueden registrar sin exponer datos personales.
 */
object ValidadorDeEventos {

    /** Regla de un campo de texto (`"type": "string"` más su `format` o `pattern`, si tiene). */
    private fun interface Regla { fun cumple(texto: String): Boolean }

    private class Esquema(val campos: Map<String, Regla>, val requeridos: Set<String> = campos.keys)

    private val TEXTO = Regla { true }
    /** `"format": "date"` (RFC 3339 full-date): AAAA-MM-DD y una fecha que exista. */
    private val FECHA = Regla { s ->
        FORMATO_FECHA.matches(s) && try { LocalDate.parse(s); true } catch (e: DateTimeParseException) { false }
    }
    private val FORMATO_FECHA = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
    /** `"pattern": "^[0-2][0-9]:[0-5][0-9]$"` (con `matches`, que exige la cadena completa). */
    private val HORA = Regex("[0-2][0-9]:[0-5][0-9]").let { r -> Regla { r.matches(it) } }

    /** Un esquema por archivo de contrato/eventos/ (todos con "additionalProperties": false). */
    private val esquemas: Map<String, Esquema> = mapOf(
        "alquilaya.visita.agendada" to Esquema(mapOf("fecha" to FECHA, "hora" to HORA, "direccion" to TEXTO)),
        "aula.tarea.creada" to Esquema(mapOf("id" to TEXTO, "titulo" to TEXTO, "entrega" to FECHA)),
    )

    /** Eventos cuyo esquema define el contrato. */
    val definidos: Set<String> get() = esquemas.keys

    /**
     * Devuelve los motivos por los que [datos] no cumple el esquema de [evento]; vacía si es válido.
     * Un evento sin esquema en el contrato solo exige que los datos sean un objeto JSON.
     */
    fun validar(evento: String, datos: String?): List<String> {
        val objeto = datos?.let { runCatching { jsonContrato.parseToJsonElement(it) }.getOrNull() } as? JsonObject
            ?: return listOf("los datos no son un objeto JSON")
        val esquema = esquemas[evento] ?: return emptyList()
        return buildList {
            esquema.requeridos.filterNot { it in objeto }.forEach { add("falta el campo '$it'") }
            objeto.forEach { (campo, valor) ->
                val regla = esquema.campos[campo]
                when {
                    regla == null -> add("campo '$campo' no permitido")
                    valor !is JsonPrimitive || !valor.isString -> add("el campo '$campo' debe ser texto")
                    !regla.cumple(valor.content) -> add("el campo '$campo' no tiene el formato del esquema")
                }
            }
        }
    }

    fun esValido(evento: String, datos: String?): Boolean = validar(evento, datos).isEmpty()
}
