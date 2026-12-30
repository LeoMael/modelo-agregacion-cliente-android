package edu.ejemplo.nucleo.plataforma

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.SystemClock
import edu.ejemplo.nucleo.NucleoApp
import edu.ejemplo.nucleo.protocolo.Clave
import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Operacion
import edu.ejemplo.nucleo.protocolo.Respuesta

/**
 * Componente de capacidades del núcleo (acción edu.ejemplo.nucleo.CAPACIDADES).
 * Atiende PEDIR_AMBITO (E5), PUBLICAR_EVENTO y SUSCRIBIR (E6).
 * Está exportado para que terceros puedan enlazarse, por eso en CADA mensaje identifica a quien
 * llama por su UID y verifica paquete y huella contra el catálogo (contrato §10).
 */
class CapacidadesService : Service() {

    private lateinit var hilo: HandlerThread
    private lateinit var messenger: Messenger

    override fun onCreate() {
        super.onCreate()
        // Hilo propio: algunos ámbitos requieren red y no deben bloquear el hilo principal.
        hilo = HandlerThread("capacidades").apply { start() }
        messenger = Messenger(Manejador(hilo.looper))
    }

    override fun onBind(intent: Intent): IBinder = messenger.binder

    override fun onDestroy() {
        hilo.quitSafely()
        super.onDestroy()
    }

    private inner class Manejador(looper: Looper) : Handler(looper) {
        override fun handleMessage(msg: Message) {
            val pedido = msg.data ?: Bundle()
            val respuesta = atender(msg.sendingUid, pedido).apply {
                putString(Clave.OP, pedido.getString(Clave.OP))
                putString(Clave.ID_PEDIDO, pedido.getString(Clave.ID_PEDIDO))
            }
            try {
                msg.replyTo?.send(Message.obtain().apply { data = respuesta })
            } catch (e: RemoteException) {
                // El servicio terminó antes de recibir la respuesta: no afecta al núcleo (RA6).
            }
        }
    }

    private fun atender(uid: Int, pedido: Bundle): Bundle {
        val inicio = SystemClock.elapsedRealtimeNanos()
        val c = (application as NucleoApp).contenedor
        if (c.registro.registrados().isEmpty()) c.registro.descubrir()

        val paquete = packageManager.getPackagesForUid(uid)?.firstOrNull { c.registro.buscar(it) != null }
        val op = Operacion.desde(pedido.getString(Clave.OP))
        val respuesta: Respuesta = if (paquete == null) {
            Respuesta.Error(CodigoError.NO_APROBADO)
        } else {
            val huellas = huellasDe(packageManager, paquete)
            when (op) {
                Operacion.PEDIR_AMBITO -> c.broker.pedirAmbito(paquete, huellas, pedido.getString(Clave.AMBITO), pedido.getString(Clave.REFERENCIA))
                Operacion.PUBLICAR_EVENTO -> c.bus.publicar(paquete, huellas, pedido.getString(Clave.EVENTO), pedido.getString(Clave.DATOS))
                Operacion.SUSCRIBIR -> c.bus.suscribir(paquete, huellas, pedido.getString(Clave.EVENTO))
                else -> Respuesta.Error(CodigoError.ERROR_INTERNO)
            }
        }
        c.bitacora.registrar(
            "pedido_de_servicio",
            mapOf(
                "servicio" to (paquete ?: "no_aprobado"),
                "op" to op?.name,
                "ambito" to pedido.getString(Clave.AMBITO),
                "nombre_evento" to pedido.getString(Clave.EVENTO),
                "codigo" to (respuesta as? Respuesta.Error)?.codigo?.name,
                "duracion_ns" to (SystemClock.elapsedRealtimeNanos() - inicio),
            ),
        )
        return respuesta.comoBundle()
    }
}
