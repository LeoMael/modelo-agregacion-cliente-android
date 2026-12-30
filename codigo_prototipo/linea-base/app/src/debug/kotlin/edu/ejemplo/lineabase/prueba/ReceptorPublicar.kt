package edu.ejemplo.lineabase.prueba

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import edu.ejemplo.lineabase.LineaBaseApp
import edu.ejemplo.lineabase.alquilaya.Visita
import edu.ejemplo.lineabase.core.Medicion
import java.time.LocalDate
import java.util.UUID

/**
 * Escenario «comunicar» en la línea base: simula que el módulo AlquilaYa agendó una visita y
 * dispara la misma llamada entre módulos que cablea LineaBaseApp (sin interfaz ni servidor).
 */
class ReceptorPublicar : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intento: Intent) {
        val m = (contexto.applicationContext as LineaBaseApp).modulos
        val id = intento.getStringExtra("id") ?: "-"
        val inicio = SystemClock.elapsedRealtimeNanos()
        m.alquilaYa.alAgendar(Visita(UUID.randomUUID().toString(), LocalDate.now().plusDays(1).toString(), "16:00", "Jr. Ejemplo 123"))
        Medicion.registrar(
            "publicacion_de_prueba",
            mapOf("id" to id, "servicio" to "alquilaya", "ok" to true, "codigo" to "", "duracion_ns" to (SystemClock.elapsedRealtimeNanos() - inicio)),
        )
    }
}
