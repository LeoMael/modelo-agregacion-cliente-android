package edu.ejemplo.kit.anfitrion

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
import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Envía operaciones del núcleo a un servicio y revisa sus respuestas contra el contrato. */
class ConectorPruebas(private val contexto: Context) {

    suspend fun pedir(s: ServicioDescubierto, op: String, extras: Bundle = Bundle()): Bundle? {
        val listo = CompletableDeferred<Messenger?>()
        val conexion = object : ServiceConnection {
            override fun onServiceConnected(n: ComponentName, b: IBinder) { listo.complete(Messenger(b)) }
            override fun onServiceDisconnected(n: ComponentName) { Bitacora.violacion("${s.paquete} se desconectó (¿terminó su proceso?)") }
            override fun onNullBinding(n: ComponentName) { listo.complete(null) }
        }
        val intento = Intent().setComponent(ComponentName.unflattenFromString(s.componente))
        if (!contexto.bindService(intento, conexion, Context.BIND_AUTO_CREATE)) {
            Bitacora.violacion("no se pudo enlazar con ${s.componente} (¿exported=\"true\"?)")
            return null
        }
        try {
            val servicio = withTimeoutOrNull(Contrato.LIMITE_LOCAL_MS) { listo.await() }
                ?: return null.also { Bitacora.violacion("${s.paquete} no devolvió un Messenger en onBind") }
            val id = UUID.randomUUID().toString()
            val respuesta = CompletableDeferred<Bundle>()
            val receptor = Messenger(object : Handler(Looper.getMainLooper()) {
                override fun handleMessage(msg: Message) { respuesta.complete(Bundle(msg.data ?: Bundle())) }
            })
            val inicio = SystemClock.elapsedRealtime()
            servicio.send(Message.obtain().apply {
                data = Bundle(extras).apply { putString("op", op); putString("id_pedido", id); putString("contract_version", Contrato.VERSION) }
                replyTo = receptor
            })
            val r = withTimeoutOrNull(Contrato.LIMITE_LOCAL_MS) { respuesta.await() }
            val ms = SystemClock.elapsedRealtime() - inicio
            if (r == null) {
                Bitacora.violacion("${s.paquete} no respondió $op en ${Contrato.LIMITE_LOCAL_MS} ms (TIEMPO_AGOTADO)")
                return null
            }
            revisarRespuesta(s.paquete, op, id, r)
            Bitacora.info("${s.paquete} respondió $op en $ms ms: ${r.getString("estado")} ${r.getString("codigo") ?: ""} ${r.getString("datos") ?: ""}")
            return r
        } finally {
            runCatching { contexto.unbindService(conexion) }
        }
    }

    private fun revisarRespuesta(paquete: String, op: String, id: String, r: Bundle) {
        if (r.getString("id_pedido") != id) Bitacora.violacion("$paquete: la respuesta a $op no devuelve el mismo id_pedido")
        when (r.getString("estado")) {
            "OK" -> Unit
            "ERROR" -> if (r.getString("codigo") !in Contrato.CODIGOS) Bitacora.violacion("$paquete: código de error no definido (${r.getString("codigo")})")
            else -> Bitacora.violacion("$paquete: \"estado\" debe ser OK o ERROR")
        }
        if (op == "ESTADO" && r.getString("estado") == "OK" && r.getString("contract_version") == null) {
            Bitacora.violacion("$paquete: ESTADO debe informar contract_version")
        }
    }
}
