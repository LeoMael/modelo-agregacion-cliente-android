package edu.ejemplo.servicio.calendario

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import edu.ejemplo.servicio.calendario.contrato.ClienteNucleo
import edu.ejemplo.servicio.calendario.contrato.Protocolo
import edu.ejemplo.servicio.calendario.contrato.SolicitudDeConsentimiento
import edu.ejemplo.servicio.calendario.contrato.mensajeDeError
import edu.ejemplo.servicio.calendario.contrato.pedirConConsentimiento
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import edu.ejemplo.servicio.calendario.contrato.ModoDePrueba

/**
 * Acción contextual "Agregar al calendario" en una tarea del núcleo. El núcleo solo pasa la
 * referencia de la tarea; los datos se piden por el ámbito aula.tareas.leer, con consentimiento.
 */
class AgregarTareaActivity : ComponentActivity() {

    private val nucleo by lazy { ClienteNucleo(applicationContext) }
    private val consentimiento = SolicitudDeConsentimiento(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModoDePrueba.cargar(this)
        val referencia = intent.getStringExtra(Protocolo.REFERENCIA)
        setContent {
            MaterialTheme {
                Surface {
                    var mensaje by remember { mutableStateOf("Agregando la tarea…") }
                    LaunchedEffect(Unit) { mensaje = agregar(referencia) }
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(mensaje)
                        Button(onClick = { finish() }) { Text("Volver") }
                    }
                }
            }
        }
    }

    private suspend fun agregar(referencia: String?): String {
        if (referencia == null) return "No se indicó la tarea."
        val r = nucleo.pedirConConsentimiento(consentimiento, "aula.tareas.leer", referencia)
        if (!r.ok) return mensajeDeError(r.codigo)
        val tarea = runCatching {
            Json.parseToJsonElement(r.datos ?: "").jsonObject["tareas"]!!.jsonArray.first().jsonObject
        }.getOrNull() ?: return mensajeDeError("NO_ENCONTRADO")
        val titulo = tarea["titulo"]?.jsonPrimitive?.content ?: ""
        val entrega = tarea["entrega"]?.jsonPrimitive?.content ?: return mensajeDeError("NO_ENCONTRADO")
        AlmacenCalendario(this).agregar(Entrada(entrega, null, "Entrega: $titulo", "Aula virtual"))
        return "Se agregó \"$titulo\" al calendario ($entrega)."
    }

    override fun onDestroy() {
        nucleo.cerrar()
        super.onDestroy()
    }
}
