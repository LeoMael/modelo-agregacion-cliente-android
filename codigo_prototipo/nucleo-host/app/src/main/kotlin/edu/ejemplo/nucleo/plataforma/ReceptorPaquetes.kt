package edu.ejemplo.nucleo.plataforma

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.ejemplo.nucleo.Contenedor

/**
 * Avisos del sistema al instalar, actualizar o desinstalar paquetes. Con ellos el núcleo
 * incorpora o retira servicios sin cambiar su código (RA2). Si el núcleo no estaba en
 * ejecución, el cambio se detecta en el siguiente descubrimiento.
 */
class ReceptorPaquetes(private val contenedor: Contenedor) : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val paquete = intento.data?.schemeSpecificPart ?: return
        val reemplazo = intento.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        when (intento.action) {
            Intent.ACTION_PACKAGE_ADDED -> contenedor.bitacora.registrar("paquete_instalado", mapOf("paquete" to paquete, "reemplazo" to reemplazo))
            Intent.ACTION_PACKAGE_REMOVED -> if (!reemplazo) {
                contenedor.bitacora.registrar("paquete_retirado", mapOf("paquete" to paquete))
                contenedor.alRetirar(paquete)
            }
        }
        contenedor.redescubrir()
    }
}
