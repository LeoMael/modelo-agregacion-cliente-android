package edu.ejemplo.lineabase.core

import android.content.Context
import kotlinx.coroutines.awaitCancellation
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Fallos provocados del escenario «fallar», por módulo (mismos modos que en los servicios del
 * modelo). Solo los activa el receptor de la variante debug de :app.
 */
object ModoDePrueba {
    enum class Modo { NINGUNO, EXCEPCION, SIN_RESPUESTA, SIN_RED }

    private val modos = ConcurrentHashMap<String, Modo>()

    fun modo(modulo: String): Modo = modos[modulo] ?: Modo.NINGUNO

    fun cargar(contexto: Context) {
        prefs(contexto).all.forEach { (modulo, valor) ->
            runCatching { Modo.valueOf(valor.toString()) }.getOrNull()?.let { modos[modulo] = it }
        }
    }

    fun fijar(contexto: Context, modulo: String, modo: Modo) {
        prefs(contexto).edit().putString(modulo, modo.name).commit()
        modos[modulo] = modo
    }

    /** Lo llama la operación de estado de cada módulo: (b) excepción no controlada, (c) sin respuesta. */
    suspend fun aplicar(modulo: String) {
        when (modo(modulo)) {
            Modo.EXCEPCION -> throw IllegalStateException("Fallo provocado en $modulo: excepción no controlada")
            Modo.SIN_RESPUESTA -> awaitCancellation()
            else -> Unit
        }
    }

    /** Lo llaman los clientes HTTP de cada módulo antes de cada pedido: (d) sin conexión con su servidor. */
    fun comprobarRed(modulo: String) {
        if (modo(modulo) == Modo.SIN_RED) {
            // Evidencia de que el fallo ocurrió de verdad (no solo que se activó el modo).
            Medicion.registrar("fallo_red_inyectado", mapOf("servicio" to modulo))
            throw IOException("sin conexión (fallo provocado)")
        }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("prueba_fallos", Context.MODE_PRIVATE)
}
