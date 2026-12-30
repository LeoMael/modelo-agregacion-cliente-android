package edu.ejemplo.servicio.biblioteca.contrato

import android.content.Context
import edu.ejemplo.servicio.biblioteca.BuildConfig
import android.os.SystemClock
import android.util.Log
import java.io.IOException

/**
 * Fallos provocados para el escenario «fallar» (Cap. III): (b) excepción no controlada,
 * (c) falta de respuesta y (d) ausencia de conexión con su servidor. Solo la variante debug
 * puede activarlos (receptor en src/debug, protegido con el permiso DUMP); en la variante
 * release el modo es siempre NINGUNO.
 */
object ModoDePrueba {
    enum class Modo { NINGUNO, EXCEPCION, SIN_RESPUESTA, SIN_RED }

    @Volatile
    var modo: Modo = Modo.NINGUNO
        private set

    fun cargar(contexto: Context) {
        if (!BuildConfig.DEBUG) return
        val guardado = prefs(contexto).getString("modo", null) ?: return
        modo = runCatching { Modo.valueOf(guardado) }.getOrDefault(Modo.NINGUNO)
    }

    fun fijar(contexto: Context, nuevo: Modo) {
        if (!BuildConfig.DEBUG) return
        prefs(contexto).edit().putString("modo", nuevo.name).commit()
        modo = nuevo
    }

    /** La llaman los clientes HTTP del servicio antes de cada pedido a su servidor. */
    fun comprobarRed() {
        if (modo == Modo.SIN_RED) {
            // Evidencia de que el fallo ocurrió de verdad (no solo que se activó el modo).
            Log.i(
                "MEDICION",
                """{"t_ns":${SystemClock.elapsedRealtimeNanos()},"evento":"fallo_red_inyectado","servicio":"${BuildConfig.APPLICATION_ID}"}""",
            )
            throw IOException("sin conexión (fallo provocado)")
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("prueba_fallos", Context.MODE_PRIVATE)
}
