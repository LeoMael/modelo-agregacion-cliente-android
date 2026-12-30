package edu.ejemplo.nucleo.ciclovida

import edu.ejemplo.nucleo.registro.Bitacora
import edu.ejemplo.nucleo.registro.EstadoServicio
import edu.ejemplo.nucleo.registro.Registro

/** Causas por las que un servicio deja de estar disponible. */
enum class CausaDeFallo { PROCESO_TERMINADO, DESCONEXION, TIEMPO_AGOTADO, ERROR_DEL_SERVICIO }

/**
 * E4. Ciclo de vida y aislamiento (RA6). Lleva el estado de cada servicio y decide cuándo
 * volver a enlazarse. No ejecuta código del servicio: solo reacciona a las señales que la
 * plataforma entrega (onServiceDisconnected, binderDied, tiempos límite).
 *
 * Política de reenlace: cuando se pierde el enlace con un servicio, el conector vuelve a
 * enlazarse en segundo plano tras 1 s, 2 s y 4 s; después de 3 intentos sin éxito deja de
 * hacerlo. Solo cuentan los intentos de reenlace (no cada señal de fallo: una misma caída
 * llega como desconexión y como binderDied). Un enlace exitoso reinicia la cuenta.
 * Los pedidos explícitos (abrir el servicio, sondear, entregar un evento) no esperan esta
 * política: se enlazan de inmediato.
 */
class Supervisor(
    private val registro: Registro,
    private val bitacora: Bitacora = Bitacora { _, _ -> },
) {
    /** Intentos de reenlace ya programados desde el último enlace exitoso. */
    private val intentos = mutableMapOf<String, Int>()

    @Synchronized
    fun conectado(paquete: String) {
        intentos.remove(paquete)
        registro.marcar(paquete, EstadoServicio.ACTIVO)
        bitacora.registrar("servicio_activo", mapOf("servicio" to paquete))
    }

    /** Un fallo solo cambia el estado de ESE servicio: el núcleo y los demás siguen igual. */
    @Synchronized
    fun fallo(paquete: String, causa: CausaDeFallo) {
        registro.marcar(paquete, EstadoServicio.NO_DISPONIBLE)
        bitacora.registrar("servicio_no_disponible", mapOf("servicio" to paquete, "causa" to causa.name))
    }

    /**
     * Espera antes del próximo intento de reenlace: 1 s, 2 s, 4 s; null cuando ya se hicieron
     * [MAX_INTENTOS] sin éxito (no se reintenta hasta que un pedido explícito vuelva a enlazarlo).
     */
    @Synchronized
    fun esperaAntesDeReintentar(paquete: String): Long? {
        val n = intentos[paquete] ?: 0
        return if (n >= MAX_INTENTOS) null else 1_000L shl n
    }

    /**
     * Registra un intento de reenlace y devuelve cuánto esperar antes de hacerlo, o null si no
     * corresponde: el servicio ya no está registrado (retirado o rechazado) o se agotaron los intentos.
     */
    @Synchronized
    fun programarReintento(paquete: String): Long? {
        if (registro.buscar(paquete) == null) return null
        val espera = esperaAntesDeReintentar(paquete)
        if (espera == null) {
            bitacora.registrar("reintentos_agotados", mapOf("servicio" to paquete))
            return null
        }
        intentos[paquete] = (intentos[paquete] ?: 0) + 1
        bitacora.registrar("reintento_programado", mapOf("servicio" to paquete, "intento" to intentos[paquete], "espera_ms" to espera))
        return espera
    }

    @Synchronized
    fun reiniciar(paquete: String) { intentos.remove(paquete) }

    companion object { const val MAX_INTENTOS = 3 }
}
