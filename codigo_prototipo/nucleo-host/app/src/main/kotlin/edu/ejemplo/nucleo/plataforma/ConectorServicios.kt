package edu.ejemplo.nucleo.plataforma

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.SystemClock
import edu.ejemplo.nucleo.ciclovida.CausaDeFallo
import edu.ejemplo.nucleo.ciclovida.Supervisor
import edu.ejemplo.nucleo.eventos.Entrega
import edu.ejemplo.nucleo.eventos.Entregador
import edu.ejemplo.nucleo.protocolo.Clave
import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Contrato
import edu.ejemplo.nucleo.protocolo.Operacion
import edu.ejemplo.nucleo.registro.Bitacora
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Conexión del núcleo con los servicios (vista de componentes y conectores):
 * servicio enlazado + Messenger, detección de fallos (onServiceDisconnected, binderDied)
 * y tiempos límite. Cada servicio corre en su propio proceso: si falla, solo se marca
 * como no disponible (RA6).
 *
 * Reenlace (E4): si se pierde un enlace establecido, se vuelve a enlazar en segundo plano según
 * la política del [Supervisor] (1 s, 2 s, 4 s; máximo 3 intentos). El reenlace solo enlaza: no
 * envía operaciones ni repite pedidos (los pedidos que fallan terminan con su error y el campo
 * `reintentable`; repetirlos lo decide quien pidió), y nunca retrasa un pedido explícito.
 */
class ConectorServicios(
    private val contexto: Context,
    private val supervisor: Supervisor,
    private val bitacora: Bitacora,
) : Entregador {

    private val conexiones = ConcurrentHashMap<String, Conexion>()
    /** Pedidos en curso: id → (servicio, espera). Si el servicio muere, se cierran sin esperar el tiempo límite. */
    private class Pendiente(val paquete: String, val espera: CompletableDeferred<Bundle>)
    private val pendientes = ConcurrentHashMap<String, Pendiente>()
    private val uidEsperado = ConcurrentHashMap<String, Int>()
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /** Reenlaces programados en segundo plano: uno por servicio como máximo. */
    private val reenlaces = ConcurrentHashMap<String, Job>()

    /** Recibe las respuestas de los servicios; descarta las que no vienen del proceso esperado. */
    private val receptor = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val datos = msg.data ?: return
            val id = datos.getString(Clave.ID_PEDIDO) ?: return
            val esperado = uidEsperado.remove(id)
            if (esperado != null && esperado != msg.sendingUid) return
            pendientes.remove(id)?.espera?.complete(Bundle(datos))
        }
    })

    private inner class Conexion(val paquete: String, val componente: String) : ServiceConnection, IBinder.DeathRecipient {
        val listo = CompletableDeferred<Messenger?>()
        @Volatile var messenger: Messenger? = null
        /** El enlace llegó a establecerse al menos una vez (solo entonces su pérdida provoca un reenlace). */
        @Volatile private var establecido = false
        private var binder: IBinder? = null

        override fun onServiceConnected(nombre: ComponentName, b: IBinder) {
            establecido = true
            binder = b
            runCatching { b.linkToDeath(this, 0) }
            messenger = Messenger(b)
            supervisor.conectado(paquete)
            listo.complete(messenger)
        }

        override fun onServiceDisconnected(nombre: ComponentName) {
            messenger = null
            cancelarPendientes(paquete)
            supervisor.fallo(paquete, CausaDeFallo.DESCONEXION)
        }

        override fun onBindingDied(nombre: ComponentName) = cerrar(CausaDeFallo.DESCONEXION)
        override fun onNullBinding(nombre: ComponentName) = cerrar(CausaDeFallo.ERROR_DEL_SERVICIO)
        override fun binderDied() = cerrar(CausaDeFallo.PROCESO_TERMINADO)

        fun cerrar(causa: CausaDeFallo?) {
            messenger = null
            runCatching { binder?.unlinkToDeath(this, 0) }
            // Una misma caída puede llegar por varias señales (binderDied, onBindingDied): solo la primera cierra.
            val primera = conexiones.remove(paquete, this)
            runCatching { contexto.unbindService(this) }
            if (!listo.isCompleted) listo.complete(null)
            cancelarPendientes(paquete)
            if (causa != null) {
                supervisor.fallo(paquete, causa)
                // Solo se reenlaza un enlace que llegó a establecerse; un enlace que nunca se
                // estableció lo sigue el propio intento (ver programarReenlace).
                if (primera && establecido) programarReenlace(paquete, componente)
            }
        }
    }

    /** Envía una operación a un servicio y espera su respuesta, con tiempo límite. */
    suspend fun pedir(
        paquete: String,
        componente: String,
        op: Operacion,
        extras: Bundle = Bundle(),
        limiteMs: Long = Contrato.TIEMPO_LIMITE_LOCAL_MS,
    ): Bundle {
        val inicio = SystemClock.elapsedRealtimeNanos()
        val messenger = conectar(paquete, componente)
            ?: return errorComoBundle(CodigoError.SERVICIO_NO_DISPONIBLE).also { medir(paquete, op, inicio, it) }

        val id = UUID.randomUUID().toString()
        val espera = CompletableDeferred<Bundle>()
        pendientes[id] = Pendiente(paquete, espera)
        uidDe(paquete)?.let { uidEsperado[id] = it }

        val mensaje = Message.obtain().apply {
            data = Bundle(extras).apply {
                putString(Clave.OP, op.name)
                putString(Clave.ID_PEDIDO, id)
                putString(Clave.CONTRACT_VERSION, Contrato.VERSION)
            }
            replyTo = receptor
        }
        try {
            messenger.send(mensaje)
        } catch (e: RemoteException) {
            pendientes.remove(id); uidEsperado.remove(id)
            conexiones[paquete]?.cerrar(CausaDeFallo.PROCESO_TERMINADO)
            return errorComoBundle(CodigoError.SERVICIO_NO_DISPONIBLE).also { medir(paquete, op, inicio, it) }
        }
        val respuesta = withTimeoutOrNull(limiteMs) { espera.await() }
        pendientes.remove(id); uidEsperado.remove(id)
        if (respuesta == null) {
            supervisor.fallo(paquete, CausaDeFallo.TIEMPO_AGOTADO)
            return errorComoBundle(CodigoError.TIEMPO_AGOTADO).also { medir(paquete, op, inicio, it) }
        }
        return respuesta.also { medir(paquete, op, inicio, it) }
    }

    /** E6: entrega de un evento a un servicio suscrito. */
    override fun entregar(entrega: Entrega) {
        alcance.launch {
            pedir(
                entrega.paquete, entrega.componente, Operacion.EVENTO,
                Bundle().apply {
                    putString(Clave.EVENTO, entrega.evento)
                    putString(Clave.DATOS, entrega.datos)
                },
            )
        }
    }

    /**
     * El proceso del servicio murió o se desenlazó: sus pedidos en curso terminan con
     * SERVICIO_NO_DISPONIBLE en lugar de esperar el tiempo límite (TIEMPO_AGOTADO).
     */
    private fun cancelarPendientes(paquete: String) {
        pendientes.entries.filter { it.value.paquete == paquete }.forEach { (id, p) ->
            if (pendientes.remove(id, p)) {
                uidEsperado.remove(id)
                p.espera.complete(errorComoBundle(CodigoError.SERVICIO_NO_DISPONIBLE))
            }
        }
    }

    /** Servicio retirado: se cierra su enlace, sin reenlace pendiente y con los intentos a cero. */
    fun desconectar(paquete: String) {
        reenlaces.remove(paquete)?.cancel()
        supervisor.reiniciar(paquete)
        conexiones[paquete]?.cerrar(causa = null)
    }

    /**
     * Programa un intento de reenlace en segundo plano si la política del supervisor lo permite.
     * No bloquea a nadie: si mientras tanto un pedido explícito ya enlazó el servicio, no hace nada.
     */
    private fun programarReenlace(paquete: String, componente: String) {
        val espera = supervisor.programarReintento(paquete) ?: return
        reenlaces.remove(paquete)?.cancel()
        reenlaces[paquete] = alcance.launch {
            delay(espera)
            val propio = coroutineContext[Job]
            var siguiente = false
            try {
                if (conexiones.containsKey(paquete)) return@launch   // ya lo enlazó un pedido explícito
                bitacora.registrar("reenlace", mapOf("servicio" to paquete))
                // Sin enlace después del intento (bindService rechazado o cerrado antes de establecerse):
                // corresponde el siguiente intento. Si quedó pendiente, Android completará el enlace.
                siguiente = conectar(paquete, componente) == null && !conexiones.containsKey(paquete)
            } finally {
                if (propio != null) reenlaces.remove(paquete, propio)
            }
            if (siguiente) programarReenlace(paquete, componente)
        }
    }

    private suspend fun conectar(paquete: String, componente: String): Messenger? {
        conexiones[paquete]?.messenger?.let { return it }
        var nueva = false
        val conexion = conexiones.computeIfAbsent(paquete) { nueva = true; Conexion(paquete, componente) }
        if (nueva) {
            val intento = Intent().setComponent(ComponentName.unflattenFromString(componente))
            val enlazado = runCatching { contexto.bindService(intento, conexion, Context.BIND_AUTO_CREATE) }.getOrDefault(false)
            if (!enlazado) {
                conexiones.remove(paquete, conexion)
                supervisor.fallo(paquete, CausaDeFallo.ERROR_DEL_SERVICIO)
                return null
            }
        }
        return withTimeoutOrNull(Contrato.TIEMPO_LIMITE_LOCAL_MS) { conexion.listo.await() }
    }

    private fun uidDe(paquete: String): Int? = try {
        if (Build.VERSION.SDK_INT >= 33) {
            contexto.packageManager.getPackageUid(paquete, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            contexto.packageManager.getPackageUid(paquete, 0)
        }
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun medir(paquete: String, op: Operacion, inicio: Long, r: Bundle) {
        bitacora.registrar(
            "pedido_a_servicio",
            mapOf(
                "servicio" to paquete,
                "op" to op.name,
                "estado" to r.getString(Clave.ESTADO),
                "codigo" to r.getString(Clave.CODIGO),
                "duracion_ns" to (SystemClock.elapsedRealtimeNanos() - inicio),
            ),
        )
    }
}
