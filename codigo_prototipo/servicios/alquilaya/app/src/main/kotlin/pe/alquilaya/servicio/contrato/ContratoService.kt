package pe.alquilaya.servicio.contrato

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import pe.alquilaya.servicio.CacheAlquilaYa

/** Atiende al núcleo: ESTADO y la tarjeta "cuartos_nuevos". Solo responde a la aplicación base. */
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
                "OBTENER_TARJETA" -> if (pedido.getString(Protocolo.TARJETA) == "cuartos_nuevos") {
                    respuesta.ok().putString(Protocolo.DATOS, CacheAlquilaYa(this@ContratoService).tarjetaJson())
                } else {
                    respuesta.error("NO_ENCONTRADO")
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
}

private fun Bundle.ok(): Bundle = apply { putString(Protocolo.ESTADO, Protocolo.OK) }

private fun Bundle.error(codigo: String): Bundle = apply {
    putString(Protocolo.ESTADO, Protocolo.ERROR)
    putString(Protocolo.CODIGO, codigo)
    putBoolean(Protocolo.REINTENTABLE, false)
}
