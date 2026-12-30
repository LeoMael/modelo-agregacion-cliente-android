package edu.ejemplo.servicio.calendario.contrato

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.SystemClock
import android.util.Log
import edu.ejemplo.servicio.calendario.AlmacenCalendario
import edu.ejemplo.servicio.calendario.Entrada
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Atiende al núcleo: ESTADO y la entrega de EVENTO. Calendario se suscribe (en su manifiesto) a
 * alquilaya.visita.agendada y aula.tarea.creada, sin saber qué servicio los publica (RA3).
 */
class ContratoService : Service() {

    private val messenger by lazy { Messenger(Manejador()) }

    override fun onCreate() {
        super.onCreate()
        ModoDePrueba.cargar(this)
    }

    override fun onBind(intent: Intent): IBinder = messenger.binder

    private inner class Manejador : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (!VerificadorNucleo.esNucleo(this@ContratoService, msg.sendingUid)) return
            when (ModoDePrueba.modo) {
                ModoDePrueba.Modo.EXCEPCION -> throw IllegalStateException("Fallo provocado: excepción no controlada")
                ModoDePrueba.Modo.SIN_RESPUESTA -> return
                else -> Unit
            }
            val pedido = msg.data ?: return
            val respuesta = Bundle()
            when (pedido.getString(Protocolo.OP)) {
                "ESTADO" -> respuesta.ok().putString(Protocolo.CONTRACT_VERSION, Protocolo.VERSION)
                "EVENTO" -> {
                    // Lado observado del indicador I6: el servicio anota cada evento que le llega.
                    Log.i(
                        "MEDICION",
                        """{"t_ns":${SystemClock.elapsedRealtimeNanos()},"evento":"evento_recibido",""" +
                            """"servicio":"$packageName","nombre":"${pedido.getString(Protocolo.EVENTO)}"}""",
                    )
                    val entrada = entradaDesde(pedido.getString(Protocolo.EVENTO), pedido.getString(Protocolo.DATOS))
                    if (entrada != null) {
                        AlmacenCalendario(this@ContratoService).agregar(entrada)
                        respuesta.ok()
                    } else {
                        respuesta.error("EVENTO_NO_DECLARADO")
                    }
                }
                else -> respuesta.error("ERROR_INTERNO")
            }
            respuesta.putString(Protocolo.OP, pedido.getString(Protocolo.OP))
            respuesta.putString(Protocolo.ID_PEDIDO, pedido.getString(Protocolo.ID_PEDIDO))
            try {
                msg.replyTo?.send(Message.obtain().apply { data = respuesta })
            } catch (e: RemoteException) {
                // El núcleo ya no espera la respuesta.
            }
        }
    }

    private fun entradaDesde(evento: String?, datos: String?): Entrada? {
        val d: JsonObject = runCatching { Json.parseToJsonElement(datos ?: "").jsonObject }.getOrNull() ?: return null
        fun campo(nombre: String) = d[nombre]?.jsonPrimitive?.content
        return when (evento) {
            "alquilaya.visita.agendada" -> {
                val fecha = campo("fecha") ?: return null
                Entrada(fecha, campo("hora"), "Visita a cuarto: ${campo("direccion") ?: ""}", "Alojamiento")
            }
            "aula.tarea.creada" -> {
                val fecha = campo("entrega") ?: return null
                Entrada(fecha, null, "Entrega: ${campo("titulo") ?: ""}", "Aula virtual")
            }
            else -> null
        }
    }
}

private fun Bundle.ok(): Bundle = apply { putString(Protocolo.ESTADO, Protocolo.OK) }

private fun Bundle.error(codigo: String): Bundle = apply {
    putString(Protocolo.ESTADO, Protocolo.ERROR)
    putString(Protocolo.CODIGO, codigo)
    putBoolean(Protocolo.REINTENTABLE, false)
}
