package edu.ejemplo.kit.anfitrion

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException

/**
 * Simula el componente de capacidades del núcleo: PEDIR_AMBITO (con consentimiento y datos
 * ficticios), PUBLICAR_EVENTO y SUSCRIBIR. Comprueba lo que el núcleo real exige al servicio.
 */
class CapacidadesService : Service() {

    private val messenger by lazy { Messenger(Manejador()) }

    override fun onBind(intent: Intent): IBinder = messenger.binder

    private inner class Manejador : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val paquete = packageManager.getPackagesForUid(msg.sendingUid)?.firstOrNull() ?: return
            val pedido = msg.data ?: Bundle()
            val op = pedido.getString("op")
            val id = pedido.getString("id_pedido")
            if (id == null) Bitacora.violacion("$paquete envió $op sin id_pedido")
            if (pedido.getString("contract_version") == null) Bitacora.violacion("$paquete envió $op sin contract_version")
            if (msg.replyTo == null) Bitacora.violacion("$paquete envió $op sin replyTo: no podrá recibir la respuesta")

            val servicio = descubrir(this@CapacidadesService).firstOrNull { it.paquete == paquete }
            val r = Bundle().apply { putString("op", op); putString("id_pedido", id) }
            when {
                servicio == null -> r.error("NO_APROBADO").also { Bitacora.violacion("$paquete no declara la acción del contrato") }
                op == "PEDIR_AMBITO" -> pedirAmbito(servicio, pedido, r)
                op == "PUBLICAR_EVENTO" || op == "SUSCRIBIR" -> {
                    val evento = pedido.getString("evento")
                    val lista = eventosDeclarados(servicio.manifiesto, if (op == "SUSCRIBIR") "suscribe" else "publica")
                    if (evento != null && evento in lista) {
                        r.putString("estado", "OK")
                        Bitacora.info("$paquete: $op $evento ${pedido.getString("datos") ?: ""}")
                    } else {
                        r.error("EVENTO_NO_DECLARADO")
                        Bitacora.violacion("$paquete: $op de un evento no declarado ($evento)")
                    }
                }
                else -> r.error("ERROR_INTERNO").also { Bitacora.violacion("$paquete: operación desconocida $op") }
            }
            try {
                msg.replyTo?.send(Message.obtain().apply { data = r })
            } catch (e: RemoteException) {
                Bitacora.info("$paquete ya no esperaba la respuesta")
            }
        }
    }

    private fun pedirAmbito(s: ServicioDescubierto, pedido: Bundle, r: Bundle) {
        val ambito = pedido.getString("ambito") ?: ""
        if (ambito !in ambitosDeclarados(s.manifiesto)) {
            r.error("AMBITO_NO_DECLARADO")
            Bitacora.violacion("${s.paquete} pidió $ambito sin declararlo en su manifiesto")
            return
        }
        when (Consentimientos.decision(s.paquete, ambito)) {
            null -> {
                r.error("SIN_CONSENTIMIENTO"); r.putBoolean("pedir_consentimiento", true)
                Bitacora.info("${s.paquete} pidió $ambito: aún sin consentimiento (debe abrir la pantalla de consentimiento)")
            }
            false -> {
                r.error("SIN_CONSENTIMIENTO"); r.putBoolean("pedir_consentimiento", false)
                Bitacora.info("${s.paquete} pidió $ambito: consentimiento negado")
            }
            true -> {
                r.putString("estado", "OK")
                r.putString("datos", datosFicticios(ambito, s.paquete, pedido.getString("referencia")))
                Bitacora.info("${s.paquete} recibió $ambito (datos ficticios)")
            }
        }
    }
}

private fun Bundle.error(codigo: String) {
    putString("estado", "ERROR")
    putString("codigo", codigo)
    putBoolean("reintentable", false)
}
