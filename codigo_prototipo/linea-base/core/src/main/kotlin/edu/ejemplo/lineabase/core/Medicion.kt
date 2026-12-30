package edu.ejemplo.lineabase.core

import android.os.SystemClock
import android.util.Log
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Registro de mediciones con el MISMO formato que el núcleo del modelo (etiqueta MEDICION,
 * reloj monotónico), para que los scripts de pruebas/metricas analicen O₁ y O₂ por igual.
 */
object Medicion {
    const val ETIQUETA = "MEDICION"

    fun registrar(evento: String, atributos: Map<String, Any?> = emptyMap()) {
        val linea = buildJsonObject {
            put("t_ns", SystemClock.elapsedRealtimeNanos())
            put("evento", evento)
            put("configuracion", "linea_base")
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
}
