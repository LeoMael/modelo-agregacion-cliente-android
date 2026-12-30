package edu.ejemplo.servicio.plantilla

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import edu.ejemplo.servicio.plantilla.contrato.ClienteNucleo
import edu.ejemplo.servicio.plantilla.contrato.ModoDePrueba
import edu.ejemplo.servicio.plantilla.contrato.SolicitudDeConsentimiento
import edu.ejemplo.servicio.plantilla.contrato.mensajeDeError
import edu.ejemplo.servicio.plantilla.contrato.pedirConConsentimiento
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Vista completa (punto de extensión "menu"): la abre el núcleo con un Intent explícito. */
class MainActivity : ComponentActivity() {

    private val nucleo by lazy { ClienteNucleo(applicationContext) }
    // Se crea como propiedad: debe registrarse antes de que la actividad esté en STARTED.
    private val consentimiento = SolicitudDeConsentimiento(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModoDePrueba.cargar(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var texto by remember { mutableStateOf("Cargando…") }
                    LaunchedEffect(Unit) { texto = saludo() }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Mi servicio", style = MaterialTheme.typography.headlineSmall)
                        Text(texto)
                    }
                }
            }
        }
    }

    /** Ejemplo de ámbito: identidad.basica, con consentimiento y manejo de errores. */
    private suspend fun saludo(): String {
        val r = nucleo.pedirConConsentimiento(consentimiento, "identidad.basica")
        if (!r.ok) return mensajeDeError(r.codigo)
        val nombre = runCatching { Json.parseToJsonElement(r.datos!!).jsonObject["nombre"]!!.jsonPrimitive.content }.getOrNull()
        return "Hola, ${nombre ?: "estudiante"}."
    }

    override fun onDestroy() {
        nucleo.cerrar()
        super.onDestroy()
    }
}
