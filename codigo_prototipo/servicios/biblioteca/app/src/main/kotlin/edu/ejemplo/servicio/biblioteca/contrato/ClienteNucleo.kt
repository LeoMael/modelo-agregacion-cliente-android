package edu.ejemplo.servicio.biblioteca.contrato

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Respuesta del núcleo a un pedido del servicio. */
data class RespuestaNucleo(
    val ok: Boolean,
    val datos: String? = null,
    val codigo: String? = null,
    val pedirConsentimiento: Boolean = false,
)

/**
 * Lado del servicio de la comunicación con el núcleo: se enlaza al componente de capacidades
 * y envía PEDIR_AMBITO o PUBLICAR_EVENTO por Messenger (contrato §3–§4).
 * Solo acepta respuestas que vengan del núcleo (contrato §10).
 */
class ClienteNucleo(private val contexto: Context) {

    private var nucleo: Messenger? = null
    private var listo = CompletableDeferred<Messenger?>()
    private val pendientes = ConcurrentHashMap<String, CompletableDeferred<Bundle>>()

    private val receptor = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (!VerificadorNucleo.esNucleo(contexto, msg.sendingUid)) return
            val datos = msg.data ?: return
            val id = datos.getString(Protocolo.ID_PEDIDO) ?: return
            pendientes.remove(id)?.complete(Bundle(datos))
        }
    })

    private val conexion = object : ServiceConnection {
        override fun onServiceConnected(nombre: ComponentName, binder: IBinder) {
            nucleo = Messenger(binder)
            listo.complete(nucleo)
        }
        override fun onServiceDisconnected(nombre: ComponentName) {
            nucleo = null
            listo = CompletableDeferred()
        }
    }

    private suspend fun conectar(): Messenger? {
        nucleo?.let { return it }
        val intento = Intent(Protocolo.ACCION_CAPACIDADES).setPackage(Protocolo.PAQUETE_NUCLEO)
        val enlazado = runCatching { contexto.bindService(intento, conexion, Context.BIND_AUTO_CREATE) }.getOrDefault(false)
        if (!enlazado) return null
        return withTimeoutOrNull(Protocolo.TIEMPO_LIMITE_LOCAL_MS) { listo.await() }
    }

    suspend fun pedirAmbito(ambito: String, referencia: String? = null): RespuestaNucleo =
        enviar("PEDIR_AMBITO", Protocolo.TIEMPO_LIMITE_RED_MS) {
            putString(Protocolo.AMBITO, ambito)
            referencia?.let { putString(Protocolo.REFERENCIA, it) }
        }

    suspend fun publicarEvento(evento: String, datosJson: String): RespuestaNucleo =
        enviar("PUBLICAR_EVENTO", Protocolo.TIEMPO_LIMITE_LOCAL_MS) {
            putString(Protocolo.EVENTO, evento)
            putString(Protocolo.DATOS, datosJson)
        }

    private suspend fun enviar(op: String, limiteMs: Long, extras: Bundle.() -> Unit): RespuestaNucleo {
        val m = conectar() ?: return RespuestaNucleo(ok = false, codigo = "NUCLEO_NO_DISPONIBLE")
        val id = UUID.randomUUID().toString()
        val espera = CompletableDeferred<Bundle>()
        pendientes[id] = espera
        val mensaje = Message.obtain().apply {
            data = Bundle().apply {
                putString(Protocolo.OP, op)
                putString(Protocolo.ID_PEDIDO, id)
                putString(Protocolo.CONTRACT_VERSION, Protocolo.VERSION)
                extras()
            }
            replyTo = receptor
        }
        try {
            m.send(mensaje)
        } catch (e: RemoteException) {
            pendientes.remove(id)
            nucleo = null
            return RespuestaNucleo(ok = false, codigo = "NUCLEO_NO_DISPONIBLE")
        }
        val r = withTimeoutOrNull(limiteMs) { espera.await() }
        pendientes.remove(id)
        r ?: return RespuestaNucleo(ok = false, codigo = "TIEMPO_AGOTADO")
        return RespuestaNucleo(
            ok = r.getString(Protocolo.ESTADO) == Protocolo.OK,
            datos = r.getString(Protocolo.DATOS),
            codigo = r.getString(Protocolo.CODIGO),
            pedirConsentimiento = r.getBoolean(Protocolo.PEDIR_CONSENTIMIENTO, false),
        )
    }

    fun cerrar() {
        if (nucleo != null) runCatching { contexto.unbindService(conexion) }
        nucleo = null
    }
}
