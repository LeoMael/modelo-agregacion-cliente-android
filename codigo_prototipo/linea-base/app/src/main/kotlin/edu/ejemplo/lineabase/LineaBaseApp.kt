package edu.ejemplo.lineabase

import android.app.Application
import edu.ejemplo.lineabase.alquilaya.AlquilaYa
import edu.ejemplo.lineabase.biblioteca.Biblioteca
import edu.ejemplo.lineabase.calendario.Calendario
import edu.ejemplo.lineabase.core.Institucion
import edu.ejemplo.lineabase.core.Medicion
import edu.ejemplo.lineabase.core.ModoDePrueba

/**
 * Composición de la línea base. A diferencia del núcleo del modelo, la aplicación CONOCE cada
 * módulo por su nombre, lo crea y cablea la comunicación entre ellos: incorporar o retirar un
 * servicio exige editar este archivo, la navegación y la configuración de Gradle.
 */
class LineaBaseApp : Application() {
    lateinit var modulos: Modulos
        private set

    override fun onCreate() {
        super.onCreate()
        ModoDePrueba.cargar(this)
        modulos = Modulos(this)
    }
}

class Modulos(app: Application) {
    val institucion = Institucion(app, BuildConfig.URL_VPS)
    val biblioteca = Biblioteca(app, institucion, BuildConfig.URL_VPS + "biblioteca/")
    val calendario = Calendario(app, institucion)
    val alquilaYa = AlquilaYa(app, institucion, BuildConfig.URL_VPS + "alquilaya/")

    init {
        // Comunicación AlquilaYa → Calendario: llamada directa entre módulos, cableada aquí.
        alquilaYa.alAgendar = { v ->
            Medicion.registrar("evento_publicado", mapOf("nombre" to "alquilaya.visita.agendada", "destinos" to 1))
            calendario.agregarVisita(v.fecha, v.hora, v.direccion)
            Medicion.registrar("evento_recibido", mapOf("servicio" to Calendario.MODULO, "nombre" to "alquilaya.visita.agendada"))
        }
    }
}
