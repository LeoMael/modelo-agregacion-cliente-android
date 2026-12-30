package edu.ejemplo.lineabase.biblioteca.prueba

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import edu.ejemplo.lineabase.biblioteca.Biblioteca
import edu.ejemplo.lineabase.biblioteca.BibliotecaPantalla
import edu.ejemplo.lineabase.core.Institucion

/**
 * Solo en la variante debug. Abre directamente la vista completa del módulo, que es la que pide datos
 * a su servidor; así el escenario «fallar» (d) ejercita de verdad el fallo de red en O₁ (la pantalla
 * principal no llama a la red del módulo y el sondeo solo consulta el estado).
 *   adb shell am start -n edu.ejemplo.lineabase/edu.ejemplo.lineabase.biblioteca.prueba.VistaModuloActivity
 * Vive en el módulo y no en :app para que se retire junto con él al aplicar el parche de retiro, sin
 * tocar los parches. La instancia del módulo se toma de la aplicación por reflexión, porque el módulo
 * no depende de :app.
 */
class VistaModuloActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val modulos = application.javaClass.getMethod("getModulos").invoke(application)!!
        fun <T> propiedad(nombre: String): T {
            @Suppress("UNCHECKED_CAST")
            return modulos.javaClass.getMethod("get" + nombre.replaceFirstChar { it.uppercase() }).invoke(modulos) as T
        }
        val modulo: Biblioteca = propiedad("biblioteca")
        val institucion: Institucion = propiedad("institucion")
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { BibliotecaPantalla(modulo, institucion.sesion?.nombre ?: "") } } }
    }
}
