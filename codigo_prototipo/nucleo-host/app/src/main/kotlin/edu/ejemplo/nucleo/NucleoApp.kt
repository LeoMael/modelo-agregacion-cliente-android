package edu.ejemplo.nucleo

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import edu.ejemplo.nucleo.aula.ClienteVps
import edu.ejemplo.nucleo.broker.Broker
import edu.ejemplo.nucleo.ciclovida.Supervisor
import edu.ejemplo.nucleo.eventos.BusDeEventos
import edu.ejemplo.nucleo.plataforma.AlmacenCatalogoPrefs
import edu.ejemplo.nucleo.plataforma.AlmacenConsentimientosPrefs
import edu.ejemplo.nucleo.plataforma.AlmacenSesion
import edu.ejemplo.nucleo.plataforma.BitacoraLogcat
import edu.ejemplo.nucleo.plataforma.ConectorServicios
import edu.ejemplo.nucleo.plataforma.DescubridorAndroid
import edu.ejemplo.nucleo.plataforma.ReceptorPaquetes
import edu.ejemplo.nucleo.registro.Registro
import edu.ejemplo.nucleo.registro.ServicioRegistrado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Aplicación base: crea los elementos del modelo y los conecta con la plataforma. */
class NucleoApp : Application() {
    lateinit var contenedor: Contenedor
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = Contenedor(this).also { it.iniciar() }
    }
}

/**
 * Composición manual de dependencias. Ninguna referencia a un servicio concreto (RA1):
 * todo lo que el núcleo sabe de los servicios lo obtiene en ejecución (RA2).
 */
class Contenedor(private val app: Application) {
    val bitacora = BitacoraLogcat()
    val cliente = ClienteVps(BuildConfig.URL_VPS.toHttpUrl())
    val almacenSesion = AlmacenSesion(app)
    val consentimientos = AlmacenConsentimientosPrefs(app)
    val registro = Registro(DescubridorAndroid(app), cliente, AlmacenCatalogoPrefs(app), bitacora) { alRetirar(it) }   // E3
    val supervisor = Supervisor(registro, bitacora)                                                     // E4
    val conector = ConectorServicios(app, supervisor, bitacora)
    val bus = BusDeEventos(registro, conector, bitacora)                                                // E6
    val broker = Broker(registro, consentimientos, cliente, cliente)                                    // E5

    private val _servicios = MutableStateFlow<List<ServicioRegistrado>>(emptyList())
    val servicios: StateFlow<List<ServicioRegistrado>> = _servicios
    /** Cambia cada vez que se revisan los consentimientos guardados (la pantalla de permisos se vuelve a leer). */
    private val _revisionPermisos = MutableStateFlow(0)
    val revisionPermisos: StateFlow<Int> = _revisionPermisos
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun iniciar() {
        almacenSesion.restaurar(cliente)
        val filtro = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(app, ReceptorPaquetes(this), filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
        redescubrir()
    }

    fun redescubrir() {
        alcance.launch {
            val actuales = registro.descubrir()
            // Retiros o deshabilitaciones ocurridos con el núcleo detenido (no hubo aviso ni diferencia en memoria).
            consentimientos.conservarSolo(actuales.map { it.paquete }.toSet())
            _servicios.value = actuales
            _revisionPermisos.value++
        }
    }

    /**
     * Retiro de un servicio: se cierran sus conexiones y se invalidan sus consentimientos.
     * Lo llaman el aviso PACKAGE_REMOVED y el registro, cuando un servicio deja de estar registrado
     * entre dos descubrimientos (desinstalado, deshabilitado con PACKAGE_CHANGED o suspendido).
     */
    fun alRetirar(paquete: String) {
        consentimientos.olvidar(paquete)
        conector.desconectar(paquete)
    }
}
