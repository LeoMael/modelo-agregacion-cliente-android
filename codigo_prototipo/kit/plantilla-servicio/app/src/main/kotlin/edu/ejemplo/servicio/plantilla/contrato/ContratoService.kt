package edu.ejemplo.servicio.plantilla.contrato

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Componente que declara la acción del contrato (contrato §2–§3). Atiende las operaciones que el
 * núcleo puede pedir: ESTADO siempre; OBTENER_TARJETA si el manifiesto declara una tarjeta;
 * EVENTO si declara suscripciones. Debe responder en menos de 3 s y sin red (usar datos guardados).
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
            // Seguridad (contrato §10): solo se atiende a la aplicación base.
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
                "OBTENER_TARJETA" -> if (pedido.getString(Protocolo.TARJETA) == "resumen") {
                    respuesta.ok().putString(
                        Protocolo.DATOS,
                        buildJsonObject { put("titulo", "Mi servicio"); put("texto", "Contenido de la tarjeta") }.toString(),
                    )
                } else {
                    respuesta.error("NO_ENCONTRADO")
                }
                // "EVENTO" -> si el manifiesto declara "suscripciones", procesar Protocolo.EVENTO y Protocolo.DATOS.
                else -> respuesta.error("ERROR_INTERNO")
            }
            // El núcleo empareja la respuesta por id_pedido: siempre se devuelve.
            respuesta.putString(Protocolo.OP, pedido.getString(Protocolo.OP))
            respuesta.putString(Protocolo.ID_PEDIDO, pedido.getString(Protocolo.ID_PEDIDO))
            try {
                msg.replyTo?.send(Message.obtain().apply { data = respuesta })
            } catch (e: RemoteException) {
                // El núcleo ya no espera la respuesta.
            }
        }
    }
}

private fun Bundle.ok(): Bundle = apply { putString(Protocolo.ESTADO, Protocolo.OK) }

private fun Bundle.error(codigo: String): Bundle = apply {
    putString(Protocolo.ESTADO, Protocolo.ERROR)
    putString(Protocolo.CODIGO, codigo)
    putBoolean(Protocolo.REINTENTABLE, false)
}
