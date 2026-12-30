package edu.ejemplo.kit.anfitrion

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Lista los servicios instalados, revisa su manifiesto y permite probar cada operación. */
class MainActivity : ComponentActivity() {
    private val conector by lazy { ConectorPruebas(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { Pantalla() } } }
    }

    @Composable
    private fun Pantalla() {
        var servicios by remember { mutableStateOf(descubrir(this)) }
        val lineas by Bitacora.lineas.collectAsState()
        val alcance = rememberCoroutineScope()
        LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Anfitrión de pruebas (contrato ${Contrato.VERSION})", style = MaterialTheme.typography.titleLarge)
                Row {
                    TextButton(onClick = { servicios = descubrir(this@MainActivity) }) { Text("Volver a descubrir") }
                    TextButton(onClick = { Consentimientos.olvidarTodo(); Bitacora.info("consentimientos borrados") }) { Text("Borrar consentimientos") }
                }
            }
            if (servicios.isEmpty()) item { Text("No hay servicios instalados que declaren la acción del contrato.") }
            items(servicios, key = { it.paquete }) { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(s.paquete, style = MaterialTheme.typography.titleSmall)
                        if (s.problemas.isEmpty()) Text("Manifiesto: sin problemas en la revisión básica")
                        s.problemas.forEach { Text("✗ $it", color = MaterialTheme.colorScheme.error) }
                        Row {
                            TextButton(onClick = { alcance.launch { conector.pedir(s, "ESTADO") } }) { Text("ESTADO") }
                            tarjetas(s).forEach { t ->
                                TextButton(onClick = {
                                    alcance.launch { conector.pedir(s, "OBTENER_TARJETA", Bundle().apply { putString("tarjeta", t) }) }
                                }) { Text("Tarjeta $t") }
                            }
                        }
                        actividades(s).forEach { (tipo, actividad) ->
                            TextButton(onClick = { abrir(s, tipo, actividad) }) { Text("Abrir $tipo") }
                        }
                    }
                }
            }
            item { Text("Registro", style = MaterialTheme.typography.titleMedium) }
            items(lineas) { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }

    private fun puntos(s: ServicioDescubierto) =
        runCatching { s.manifiesto!!["puntos_de_extension"]!!.jsonArray.map { it.jsonObject } }.getOrDefault(emptyList())

    private fun tarjetas(s: ServicioDescubierto) = puntos(s)
        .filter { it["tipo"]?.jsonPrimitive?.content == "tarjeta" }
        .mapNotNull { it["id"]?.jsonPrimitive?.content }

    private fun actividades(s: ServicioDescubierto) = puntos(s).mapNotNull { p ->
        val tipo = p["tipo"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val actividad = p["activity"]?.jsonPrimitive?.content ?: return@mapNotNull null
        tipo to actividad
    }

    /** Igual que el núcleo: Intent explícito; para la acción contextual, con contexto y referencia de prueba. */
    private fun abrir(s: ServicioDescubierto, tipo: String, actividad: String) {
        val nombre = if (actividad.startsWith(".")) s.paquete + actividad else actividad
        val intento = Intent().setClassName(s.paquete, nombre).putExtra("contract_version", Contrato.VERSION)
        if (tipo == "accion_contextual") intento.putExtra("contexto", "aula.tarea").putExtra("referencia", "T-000")
        try {
            startActivity(intento)
            Bitacora.info("se abrió $nombre ($tipo)")
        } catch (e: ActivityNotFoundException) {
            Bitacora.violacion("$nombre no existe en ${s.paquete}")
        } catch (e: SecurityException) {
            Bitacora.violacion("$nombre no es exported=\"true\"")
        }
    }
}
