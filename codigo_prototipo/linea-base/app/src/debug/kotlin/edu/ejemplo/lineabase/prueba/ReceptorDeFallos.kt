package edu.ejemplo.lineabase.prueba

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import edu.ejemplo.lineabase.core.Medicion
import edu.ejemplo.lineabase.core.ModoDePrueba

/**
 * adb shell am broadcast -f 0x20 -a edu.ejemplo.prueba.FALLO -n edu.ejemplo.lineabase/.prueba.ReceptorDeFallos \
 *     --es modulo biblioteca|calendario|alquilaya --es modo excepcion|sin_respuesta|sin_red|ninguno
 */
class ReceptorDeFallos : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val modulo = intento.getStringExtra("modulo") ?: return
        val modo = runCatching { ModoDePrueba.Modo.valueOf(intento.getStringExtra("modo")!!.uppercase()) }.getOrNull() ?: return
        ModoDePrueba.fijar(contexto, modulo, modo)
        Medicion.registrar("modo_de_prueba", mapOf("servicio" to modulo, "modo" to modo.name))
    }
}
