package edu.ejemplo.nucleo.eventos

import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Respuesta
import edu.ejemplo.nucleo.registro.Bitacora
import edu.ejemplo.nucleo.registro.Registro

/** Entrega de un evento a un servicio suscrito. */
data class Entrega(val paquete: String, val componente: String, val evento: String, val datos: String)

/** Puerto de salida: en Android, el conector se enlaza al servicio y le envía EVENTO. */
fun interface Entregador {
    fun entregar(entrega: Entrega)
}

/**
 * E6. Bus de eventos en el núcleo (coreografía, RA3): quien publica no conoce a los
 * suscriptores, y el suscriptor no sabe quién publicó.
 */
class BusDeEventos(
    private val registro: Registro,
    private val entregador: Entregador,
    private val bitacora: Bitacora = Bitacora { _, _ -> },
) {
    /** Evento publicado por un servicio (PUBLICAR_EVENTO). */
    fun publicar(paquete: String, huellas: Set<String>, evento: String?, datos: String?): Respuesta {
        val origen = registro.buscar(paquete)
        if (origen == null || !registro.estaAprobado(paquete, huellas)) return Respuesta.Error(CodigoError.NO_APROBADO)
        if (evento == null || !origen.manifiesto.publica(evento)) return Respuesta.Error(CodigoError.EVENTO_NO_DECLARADO)
        if (!datosValidos(evento, datos)) return Respuesta.Error(CodigoError.DATOS_INVALIDOS)
        repartir(evento, datos!!, excluir = paquete)
        return Respuesta.Ok()
    }

    /** Eventos propios del núcleo (por ejemplo, aula.tarea.creada). Sus datos cumplen el mismo esquema. */
    fun publicarDelNucleo(evento: String, datos: String): Respuesta {
        require(evento.startsWith("aula.")) { "el núcleo solo publica eventos aula.*" }
        if (!datosValidos(evento, datos)) return Respuesta.Error(CodigoError.DATOS_INVALIDOS)
        repartir(evento, datos, excluir = null)
        return Respuesta.Ok()
    }

    /** SUSCRIBIR: solo confirma; la entrega se basa en lo declarado en el manifiesto (contrato §7). */
    fun suscribir(paquete: String, huellas: Set<String>, evento: String?): Respuesta {
        val s = registro.buscar(paquete)
        if (s == null || !registro.estaAprobado(paquete, huellas)) return Respuesta.Error(CodigoError.NO_APROBADO)
        return if (evento != null && s.manifiesto.suscribe(evento)) Respuesta.Ok()
        else Respuesta.Error(CodigoError.EVENTO_NO_DECLARADO)
    }

    private fun repartir(evento: String, datos: String, excluir: String?) {
        val destinos = registro.registrados().filter { it.paquete != excluir && it.manifiesto.suscribe(evento) }
        bitacora.registrar("evento_publicado", mapOf("nombre" to evento, "destinos" to destinos.size))
        destinos.forEach { entregador.entregar(Entrega(it.paquete, it.componente, evento, datos)) }
    }

    /** Contrato §7: los datos se validan con eventos/<evento>.schema.json antes de repartirlos. */
    private fun datosValidos(evento: String, datos: String?): Boolean {
        val motivos = ValidadorDeEventos.validar(evento, datos)
        if (motivos.isNotEmpty()) {
            // Los motivos nombran campos, no valores: no hay datos personales en la bitácora.
            bitacora.registrar("evento_rechazado", mapOf("nombre" to evento, "motivo" to motivos.joinToString("; ")))
        }
        return motivos.isEmpty()
    }
}
