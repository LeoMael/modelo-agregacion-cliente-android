package edu.ejemplo.servicio.biblioteca.contrato

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log

/**
 * Solo en la variante debug. Activa un modo de fallo desde adb:
 *   adb shell am broadcast -f 0x20 -a edu.ejemplo.prueba.FALLO \
 *       -n edu.ejemplo.servicio.biblioteca/.contrato.ReceptorDeFallos --es modo excepcion|sin_respuesta|sin_red|ninguno
 */
class ReceptorDeFallos : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val pedido = intento.getStringExtra("modo")?.uppercase() ?: return
        val modo = runCatching { ModoDePrueba.Modo.valueOf(pedido) }.getOrNull() ?: return
        ModoDePrueba.fijar(contexto, modo)
        Log.i(
            "MEDICION",
            """{"t_ns":${SystemClock.elapsedRealtimeNanos()},"evento":"modo_de_prueba",""" +
                """"servicio":"${contexto.packageName}","modo":"${modo.name}"}""",
        )
    }
}
