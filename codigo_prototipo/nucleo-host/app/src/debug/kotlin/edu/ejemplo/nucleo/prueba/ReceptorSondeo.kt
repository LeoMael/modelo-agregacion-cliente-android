package edu.ejemplo.nucleo.prueba

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import edu.ejemplo.nucleo.NucleoApp
import edu.ejemplo.nucleo.protocolo.Clave
import edu.ejemplo.nucleo.protocolo.Operacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

/**
 * Solo en la variante debug. Sondeo del escenario «fallar» (Cap. III):
 *  1. "sondeo_inicio": la aplicación base atendió el pedido; con su PID se comprueba que no se
 *     reinició (I7).
 *  2. "sondeo_servicio": una línea por servicio registrado con el resultado de ESTADO (I8).
 *     Los pedidos van en paralelo y cada uno tiene el tiempo límite del contrato.
 * La línea base registra las mismas líneas, de modo que el análisis es idéntico en O₁ y O₂.
 *   adb shell am broadcast -a edu.ejemplo.prueba.SONDEO -n edu.ejemplo.nucleo/.prueba.ReceptorSondeo --es id <id>
 * No nombra ningún servicio: los toma del registro en ejecución (RA1).
 */
class ReceptorSondeo : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val c = (contexto.applicationContext as NucleoApp).contenedor
        val id = intento.getStringExtra("id") ?: "-"
        c.bitacora.registrar("sondeo_inicio", mapOf("id" to id, "pid" to Process.myPid()))
        val pendiente = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                c.registro.registrados().map { s ->
                    async {
                        val inicio = SystemClock.elapsedRealtimeNanos()
                        val r = c.conector.pedir(s.paquete, s.componente, Operacion.ESTADO)
                        c.bitacora.registrar(
                            "sondeo_servicio",
                            mapOf(
                                "id" to id,
                                "servicio" to s.paquete,
                                "resultado" to (r.getString(Clave.CODIGO) ?: r.getString(Clave.ESTADO) ?: "SIN_DATO"),
                                "duracion_ns" to (SystemClock.elapsedRealtimeNanos() - inicio),
                            ),
                        )
                    }
                }.awaitAll()
            } finally {
                pendiente.finish()
            }
        }
    }
}
