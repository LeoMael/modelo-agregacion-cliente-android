package edu.ejemplo.nucleo.prueba

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.ejemplo.nucleo.NucleoApp
import edu.ejemplo.nucleo.broker.Decision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Solo en la variante debug. Deja registrada la decisión de consentimiento de un servicio, como si el
 * estudiante ya la hubiera tomado en la pantalla del núcleo. Lo usa el escenario «fallar» (d): un
 * servicio solo llega a su servidor con sus consentimientos concedidos (p. ej. Biblioteca necesita
 * identidad.basica); sin ellos, el fallo de red no se ejercitaría.
 *   adb shell am broadcast -f 0x20 -a edu.ejemplo.prueba.CONSENTIMIENTO \
 *       -n edu.ejemplo.nucleo/.prueba.ReceptorConsentimiento --es servicio <paquete> [--es ambito <ámbito>] [--es decision concedido|negado]
 * Sin --es ambito, aplica a todos los ámbitos que declara el manifiesto del servicio. No nombra ningún
 * servicio: lo toma del registro en ejecución (RA1).
 */
class ReceptorConsentimiento : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val c = (contexto.applicationContext as NucleoApp).contenedor
        val paquete = intento.getStringExtra("servicio") ?: return
        val decision = runCatching { Decision.valueOf((intento.getStringExtra("decision") ?: "concedido").uppercase()) }.getOrNull() ?: return
        val pendiente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // El núcleo puede estar recién iniciado: si el servicio aún no figura, se descubre ahora.
                val servicio = c.registro.buscar(paquete) ?: run { c.registro.descubrir(); c.registro.buscar(paquete) }
                val ambitos = intento.getStringExtra("ambito")?.let { listOf(it) }
                    ?: servicio?.manifiesto?.ambitos?.map { it.ambito }.orEmpty()
                ambitos.filter { servicio?.manifiesto?.declaraAmbito(it) == true }.forEach { ambito ->
                    c.broker.registrarDecision(paquete, ambito, decision)
                    c.bitacora.registrar("consentimiento", mapOf("servicio" to paquete, "ambito" to ambito, "decision" to decision.name, "origen" to "prueba"))
                }
            } finally {
                pendiente.finish()
            }
        }
    }
}
