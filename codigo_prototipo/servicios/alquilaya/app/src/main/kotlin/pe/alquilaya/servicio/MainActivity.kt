package pe.alquilaya.servicio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import pe.alquilaya.servicio.contrato.ClienteNucleo
import pe.alquilaya.servicio.contrato.SolicitudDeConsentimiento
import pe.alquilaya.servicio.contrato.mensajeDeError
import pe.alquilaya.servicio.contrato.pedirConConsentimiento
import java.time.LocalDate
import pe.alquilaya.servicio.contrato.ModoDePrueba

/** Vista completa de AlquilaYa: cuartos disponibles y agenda de visitas. */
class MainActivity : ComponentActivity() {

    private val nucleo by lazy { ClienteNucleo(applicationContext) }
    private val consentimiento = SolicitudDeConsentimiento(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModoDePrueba.cargar(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    var cuartos by remember { mutableStateOf<List<Cuarto>>(emptyList()) }
                    var aviso by remember { mutableStateOf<String?>(null) }
                    val alcance = rememberCoroutineScope()

                    LaunchedEffect(Unit) {
                        when (val r = withContext(Dispatchers.IO) { ClienteAlquilaYa.cuartos() }) {
                            is Resultado.Ok -> { cuartos = r.valor; CacheAlquilaYa(this@MainActivity).guardar(r.valor) }
                            else -> aviso = mensajeDeError("SIN_CONEXION")
                        }
                    }

                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("AlquilaYa", style = MaterialTheme.typography.headlineSmall)
                        aviso?.let { Text(it) }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(cuartos, key = { it.id }) { c ->
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(c.titulo, style = MaterialTheme.typography.titleSmall)
                                        Text("${c.direccion} · S/ ${c.precio}")
                                        Button(onClick = { alcance.launch { aviso = agendar(c) } }) {
                                            Text("Agendar visita mañana a las 16:00")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 1) Pide al núcleo un token verificable (identidad.token, nivel L1-verificable).
     * 2) Lo presenta a su propio servidor, que verifica firma y audiencia.
     * 3) Publica el evento alquilaya.visita.agendada; el núcleo lo entrega a quien lo declaró.
     */
    private suspend fun agendar(c: Cuarto): String {
        val r = nucleo.pedirConConsentimiento(consentimiento, "identidad.token")
        if (!r.ok) return mensajeDeError(r.codigo)
        val token = runCatching { Json.parseToJsonElement(r.datos!!).jsonObject["token"]!!.jsonPrimitive.content }
            .getOrNull() ?: return mensajeDeError("ERROR_INTERNO")

        val fecha = LocalDate.now().plusDays(1).toString()
        val visita = when (val v = withContext(Dispatchers.IO) { ClienteAlquilaYa.agendar(token, c.id, fecha, "16:00") }) {
            is Resultado.Ok -> v.valor
            Resultado.NoAutorizado -> return "El servidor de AlquilaYa no aceptó la credencial."
            Resultado.SinConexion -> return mensajeDeError("SIN_CONEXION")
        }

        val evento = buildJsonObject {
            put("fecha", visita.fecha)
            put("hora", visita.hora)
            put("direccion", visita.direccion)
        }.toString()
        val p = nucleo.publicarEvento("alquilaya.visita.agendada", evento)
        return if (p.ok) "Visita agendada para el ${visita.fecha} a las ${visita.hora}."
        else "Visita agendada, pero no se pudo avisar a la aplicación base (${p.codigo})."
    }

    override fun onDestroy() {
        nucleo.cerrar()
        super.onDestroy()
    }
}
