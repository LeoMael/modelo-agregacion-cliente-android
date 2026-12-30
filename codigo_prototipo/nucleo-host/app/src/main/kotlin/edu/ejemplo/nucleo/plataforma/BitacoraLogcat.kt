package edu.ejemplo.nucleo.plataforma

import android.os.SystemClock
import android.util.Log
import edu.ejemplo.nucleo.registro.Bitacora
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Registro de mediciones (instrumento de la tesis): una línea JSON por evento en Logcat,
 * con la etiqueta MEDICION y el reloj monotónico del sistema. Nunca incluye datos personales.
 * Los scripts de pruebas/metricas la convierten en CSV.
 */
class BitacoraLogcat : Bitacora {
    override fun registrar(evento: String, atributos: Map<String, Any?>) {
        val linea = buildJsonObject {
            put("t_ns", SystemClock.elapsedRealtimeNanos())
            put("evento", evento)
            atributos.forEach { (nombre, valor) ->
                // "t_ns" y "evento" son del registro: un atributo con ese nombre no debe pisarlos.
                val clave = if (nombre == "t_ns" || nombre == "evento") "dato_$nombre" else nombre
                when (valor) {
                    null -> put(clave, JsonNull)
                    is Number -> put(clave, valor)
                    is Boolean -> put(clave, valor)
                    else -> put(clave, valor.toString())
                }
            }
        }
        Log.i(ETIQUETA, linea.toString())
    }

    companion object { const val ETIQUETA = "MEDICION" }
}
