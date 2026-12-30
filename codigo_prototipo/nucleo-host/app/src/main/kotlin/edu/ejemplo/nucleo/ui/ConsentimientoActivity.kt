package edu.ejemplo.nucleo.ui

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import edu.ejemplo.nucleo.NucleoApp
import edu.ejemplo.nucleo.broker.Decision
import edu.ejemplo.nucleo.plataforma.huellasDe
import edu.ejemplo.nucleo.protocolo.Clave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Consentimiento (E5, contrato §6). La abre el servicio que está en primer plano con
 * startActivityForResult. El núcleo identifica al servicio por getCallingActivity(), verifica que
 * esté aprobado y que haya declarado el ámbito, y muestra el motivo de su manifiesto.
 */
class ConsentimientoActivity : ComponentActivity() {

    private sealed interface Estado {
        data object Cargando : Estado
        data class Pregunta(val servicio: String, val motivo: String) : Estado
        data object Rechazado : Estado
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val paquete = callingActivity?.packageName
        val ambito = intent.getStringExtra(Clave.AMBITO)
        if (paquete == null || ambito == null) {
            setResult(Activity.RESULT_CANCELED); finish(); return
        }
        val c = (application as NucleoApp).contenedor

        setContent {
            MaterialTheme {
                Surface {
                    var estado by remember { mutableStateOf<Estado>(Estado.Cargando) }
                    LaunchedEffect(Unit) {
                        estado = withContext(Dispatchers.IO) {
                            if (c.registro.buscar(paquete) == null) c.registro.descubrir()
                            val nombre = c.registro.buscar(paquete)?.manifiesto?.nombre ?: paquete
                            c.broker.motivoParaConsentir(paquete, huellasDe(packageManager, paquete), ambito)
                                .fold({ Estado.Pregunta(nombre, it) }, { Estado.Rechazado })
                        }
                    }
                    when (val e = estado) {
                        Estado.Cargando -> Text("Verificando…", Modifier.padding(24.dp))
                        Estado.Rechazado -> Rechazo { setResult(Activity.RESULT_CANCELED); finish() }
                        is Estado.Pregunta -> Pregunta(
                            servicio = e.servicio,
                            datos = descripcionDe(ambito),
                            motivo = e.motivo,
                            alPermitir = {
                                c.broker.registrarDecision(paquete, ambito, Decision.CONCEDIDO)
                                c.bitacora.registrar("consentimiento", mapOf("servicio" to paquete, "ambito" to ambito, "decision" to "CONCEDIDO"))
                                setResult(Activity.RESULT_OK); finish()
                            },
                            alNegar = {
                                c.broker.registrarDecision(paquete, ambito, Decision.NEGADO)
                                c.bitacora.registrar("consentimiento", mapOf("servicio" to paquete, "ambito" to ambito, "decision" to "NEGADO"))
                                setResult(Activity.RESULT_CANCELED); finish()
                            },
                        )
                    }
                }
            }
        }
    }

    private fun descripcionDe(ambito: String): String = when (ambito) {
        "identidad.basica" -> "tu nombre y un identificador anónimo propio de este servicio"
        "identidad.token" -> "una credencial temporal que demuestra que eres estudiante"
        "aula.cursos.leer" -> "la lista de tus cursos"
        "aula.tareas.leer" -> "tus tareas del aula virtual"
        else -> ambito
    }
}

@Composable
private fun Pregunta(servicio: String, datos: String, motivo: String, alPermitir: () -> Unit, alNegar: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("¿Permitir que $servicio acceda a $datos?", style = MaterialTheme.typography.titleMedium)
        Text("Motivo indicado por el servicio: $motivo")
        Text("Puedes revocar este permiso desde la aplicación base.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = alNegar) { Text("No permitir") }
            Button(onClick = alPermitir) { Text("Permitir") }
        }
    }
}

@Composable
private fun Rechazo(alCerrar: () -> Unit) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Este servicio no está aprobado o no declaró el dato que solicita.")
        Button(onClick = alCerrar) { Text("Cerrar") }
    }
}
