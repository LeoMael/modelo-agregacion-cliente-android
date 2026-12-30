package edu.ejemplo.lineabase.prueba

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import edu.ejemplo.lineabase.LineaBaseApp
import edu.ejemplo.lineabase.core.Medicion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Mismo sondeo que el núcleo del modelo: "sondeo_inicio" y una línea "sondeo_servicio" por módulo.
 * Las llamadas son directas y SIN protección adicional (práctica convencional): una excepción no
 * controlada en un módulo termina el proceso de toda la aplicación, y un módulo que no responde
 * deja sin línea su resultado. El receptor se libera a los 5 s para no provocar un ANR.
 */
class ReceptorSondeo : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val m = (contexto.applicationContext as LineaBaseApp).modulos
        val id = intento.getStringExtra("id") ?: "-"
        Medicion.registrar("sondeo_inicio", mapOf("id" to id, "pid" to Process.myPid()))
        val pendiente = goAsync()
        val alcance = CoroutineScope(Dispatchers.Main)
        val llamadas = listOf(
            "biblioteca" to suspend { m.biblioteca.estado() },
            "calendario" to suspend { m.calendario.estado() },
            "alquilaya" to suspend { m.alquilaYa.estado() },
        ).map { (modulo, estado) ->
            alcance.launch {
                val inicio = SystemClock.elapsedRealtimeNanos()
                val r = estado()
                Medicion.registrar(
                    "sondeo_servicio",
                    mapOf("id" to id, "servicio" to modulo, "resultado" to r, "duracion_ns" to (SystemClock.elapsedRealtimeNanos() - inicio)),
                )
            }
        }
        alcance.launch {
            withTimeoutOrNull(5_000) { llamadas.forEach { it.join() } }
            pendiente.finish()
        }
    }
}
