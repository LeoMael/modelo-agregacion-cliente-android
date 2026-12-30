package edu.ejemplo.lineabase.alquilaya

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import java.time.LocalDate

@Composable
fun AlquilaYaPantalla(alquilaYa: AlquilaYa) {
    var cuartos by remember { mutableStateOf<List<Cuarto>>(emptyList()) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        when (val r = withContext(Dispatchers.IO) { alquilaYa.cuartos() }) {
            is Resultado.Ok -> cuartos = r.valor
            else -> aviso = "Sin conexión con el servidor de AlquilaYa."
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
                        Button(onClick = {
                            alcance.launch {
                                val fecha = LocalDate.now().plusDays(1).toString()
                                aviso = when (val v = withContext(Dispatchers.IO) { alquilaYa.agendar(c.id, fecha, "16:00") }) {
                                    is Resultado.Ok -> "Visita agendada para el ${v.valor.fecha} a las ${v.valor.hora}."
                                    Resultado.NoAutorizado -> "El servidor de AlquilaYa no aceptó la credencial."
                                    Resultado.SinConexion -> "Sin conexión con el servidor de AlquilaYa."
                                }
                            }
                        }) { Text("Agendar visita mañana a las 16:00") }
                    }
                }
            }
        }
    }
}
