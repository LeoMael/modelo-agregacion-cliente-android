package edu.ejemplo.servicio.biblioteca

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import edu.ejemplo.servicio.biblioteca.contrato.ClienteNucleo
import edu.ejemplo.servicio.biblioteca.contrato.SolicitudDeConsentimiento
import edu.ejemplo.servicio.biblioteca.contrato.mensajeDeError
import edu.ejemplo.servicio.biblioteca.contrato.pedirConConsentimiento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import edu.ejemplo.servicio.biblioteca.contrato.ModoDePrueba

/** Vista completa del servicio: préstamos del estudiante. */
class MainActivity : ComponentActivity() {

    private val nucleo by lazy { ClienteNucleo(applicationContext) }
    private val consentimiento = SolicitudDeConsentimiento(this)

    private sealed interface Estado {
        data object Cargando : Estado
        data class Error(val mensaje: String) : Estado
        data class Listo(val nombre: String, val prestamos: List<Prestamo>) : Estado
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModoDePrueba.cargar(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var estado by remember { mutableStateOf<Estado>(Estado.Cargando) }
                    LaunchedEffect(Unit) { estado = cargar() }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Biblioteca", style = MaterialTheme.typography.headlineSmall)
                        when (val e = estado) {
                            Estado.Cargando -> Text("Cargando…")
                            is Estado.Error -> Text(e.mensaje, color = MaterialTheme.colorScheme.error)
                            is Estado.Listo -> {
                                Text("Préstamos de ${e.nombre}")
                                if (e.prestamos.isEmpty()) Text("No tienes préstamos vigentes.")
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(e.prestamos) { p ->
                                        Text("${p.titulo} · vence ${p.vence}" + if (p.vencePronto()) " (pronto)" else "")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun cargar(): Estado {
        // Identidad básica: identificador seudónimo y nombre, con consentimiento (nivel L1-local).
        val r = nucleo.pedirConConsentimiento(consentimiento, "identidad.basica")
        if (!r.ok) return Estado.Error(mensajeDeError(r.codigo))
        val datos = Json.parseToJsonElement(r.datos ?: "{}").jsonObject
        val id = datos["id_seudonimo"]?.jsonPrimitive?.content ?: return Estado.Error(mensajeDeError("ERROR_INTERNO"))
        val nombre = datos["nombre"]?.jsonPrimitive?.content ?: ""
        val prestamos = withContext(Dispatchers.IO) { ClienteBiblioteca.prestamos(id) }
            ?: return Estado.Error(mensajeDeError("SIN_CONEXION")) // necesita red y no hay: lo muestra (K1 §7)
        CacheBiblioteca(this).guardar(prestamos)
        return Estado.Listo(nombre, prestamos)
    }

    override fun onDestroy() {
        nucleo.cerrar()
        super.onDestroy()
    }
}
