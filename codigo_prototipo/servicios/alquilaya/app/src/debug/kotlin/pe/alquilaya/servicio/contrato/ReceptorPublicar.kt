package pe.alquilaya.servicio.contrato

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

/**
 * Solo en la variante debug. Escenario «comunicar»: publica alquilaya.visita.agendada con datos
 * ficticios por el contrato (PUBLICAR_EVENTO), sin pasar por la interfaz ni por el servidor:
 *   adb shell am broadcast -f 0x20 -a edu.ejemplo.prueba.PUBLICAR \
 *       -n pe.alquilaya.servicio/.contrato.ReceptorPublicar --es id E-comunicar-alquilaya-01
 */
class ReceptorPublicar : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val id = intento.getStringExtra("id") ?: "-"
        val pendiente = goAsync()
        val app = contexto.applicationContext
        CoroutineScope(Dispatchers.Main).launch {
            val nucleo = ClienteNucleo(app)
            try {
                val datos = buildJsonObject {
                    put("fecha", LocalDate.now().plusDays(1).toString())
                    put("hora", "16:00")
                    put("direccion", "Jr. Ejemplo 123")
                }.toString()
                val inicio = SystemClock.elapsedRealtimeNanos()
                val r = nucleo.publicarEvento("alquilaya.visita.agendada", datos)
                Log.i(
                    "MEDICION",
                    """{"t_ns":${SystemClock.elapsedRealtimeNanos()},"evento":"publicacion_de_prueba","id":"$id",""" +
                        """"servicio":"${app.packageName}","ok":${r.ok},"codigo":"${r.codigo ?: ""}",""" +
                        """"duracion_ns":${SystemClock.elapsedRealtimeNanos() - inicio}}""",
                )
            } finally {
                nucleo.cerrar()
                pendiente.finish()
            }
        }
    }
}
