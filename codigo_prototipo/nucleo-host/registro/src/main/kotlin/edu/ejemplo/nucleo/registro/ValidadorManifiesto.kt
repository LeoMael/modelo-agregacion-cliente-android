package edu.ejemplo.nucleo.registro

import edu.ejemplo.nucleo.protocolo.Ambito
import edu.ejemplo.nucleo.protocolo.Manifiesto
import edu.ejemplo.nucleo.protocolo.jsonContrato
import kotlinx.serialization.SerializationException

/**
 * Valida un manifiesto con las mismas reglas que contrato/manifiesto.schema.json.
 * Se implementa en Kotlin para no cargar un validador de JSON Schema en la aplicación;
 * una prueba unitaria comprueba que ambos coinciden.
 */
object ValidadorManifiesto {

    sealed interface Resultado {
        data class Valido(val manifiesto: Manifiesto) : Resultado
        data class Invalido(val motivos: List<String>) : Resultado
    }

    private val ID = Regex("""^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$""")
    private val VERSION_CONTRATO = Regex("""^[0-9]+\.[0-9]+$""")
    private val VERSION = Regex("""^[0-9]+\.[0-9]+\.[0-9]+$""")
    private val ID_TARJETA = Regex("""^[a-z][a-z0-9_]*$""")
    private val EVENTO = Regex("""^[a-z0-9_]+(\.[a-z0-9_]+)+$""")
    private val HOST = Regex("""^(?=.{1,253}$)([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)(\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$""")
    private val TIPOS_PUBLICADOR = setOf("institucional", "estudiante", "entidad_externa")
    private val CONTEXTOS = setOf("aula.tarea", "aula.curso")

    fun validar(json: String): Resultado {
        val m = try {
            jsonContrato.decodeFromString(Manifiesto.serializer(), json)
        } catch (e: SerializationException) {
            return Resultado.Invalido(listOf("JSON no conforme: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            return Resultado.Invalido(listOf("JSON no conforme: ${e.message}"))
        }
        val motivos = buildList {
            if (!VERSION_CONTRATO.matches(m.versionContrato)) add("contract_version con formato inválido")
            if (!ID.matches(m.id)) add("id con formato inválido")
            if (m.nombre.isEmpty() || m.nombre.length > 40) add("nombre debe tener entre 1 y 40 caracteres")
            if (!VERSION.matches(m.version)) add("version con formato inválido")
            if (m.publicador.nombre.isEmpty()) add("publicador.nombre vacío")
            if (m.publicador.tipo !in TIPOS_PUBLICADOR) add("publicador.tipo no permitido")
            if (m.puntosDeExtension.isEmpty()) add("debe declarar al menos un punto de extensión")
            m.puntosDeExtension.forEachIndexed { i, p ->
                val titulo = p.titulo
                val idTarjeta = p.id
                when (p.tipo) {
                    "menu" -> {
                        if (titulo == null || titulo.length > 30) add("punto $i (menu): título obligatorio de hasta 30 caracteres")
                        if (p.activity == null) add("punto $i (menu): activity obligatoria")
                        if (p.id != null || p.contexto != null) add("punto $i (menu): campos no permitidos")
                    }
                    "tarjeta" -> {
                        if (idTarjeta == null || !ID_TARJETA.matches(idTarjeta)) add("punto $i (tarjeta): id obligatorio con formato válido")
                        if (p.titulo != null || p.activity != null || p.contexto != null) add("punto $i (tarjeta): campos no permitidos")
                    }
                    "accion_contextual" -> {
                        if (p.contexto !in CONTEXTOS) add("punto $i (accion_contextual): contexto no permitido")
                        if (titulo == null || titulo.length > 30) add("punto $i (accion_contextual): título obligatorio de hasta 30 caracteres")
                        if (p.activity == null) add("punto $i (accion_contextual): activity obligatoria")
                        if (p.id != null) add("punto $i (accion_contextual): campos no permitidos")
                    }
                    else -> add("punto $i: tipo '${p.tipo}' desconocido")
                }
            }
            m.ambitos.forEach {
                if (Ambito.desde(it.ambito) == null) add("ámbito '${it.ambito}' desconocido")
                if (it.motivo.length !in 5..120) add("motivo de '${it.ambito}' debe tener entre 5 y 120 caracteres")
            }
            if (m.ambitos.size != m.ambitos.toSet().size) add("ámbitos repetidos")
            (m.eventos.publica + m.eventos.suscribe).forEach {
                if (!EVENTO.matches(it)) add("evento '$it' con formato inválido")
            }
            if (m.eventos.publica.size != m.eventos.publica.toSet().size) add("eventos publicados repetidos")
            if (m.eventos.suscribe.size != m.eventos.suscribe.toSet().size) add("suscripciones repetidas")
            m.red.dominios.forEach { if (!HOST.matches(it)) add("dominio '$it' inválido") }
            if (m.red.dominios.size != m.red.dominios.toSet().size) add("dominios repetidos")
        }
        return if (motivos.isEmpty()) Resultado.Valido(m) else Resultado.Invalido(motivos)
    }
}
