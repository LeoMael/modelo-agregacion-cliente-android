package edu.ejemplo.lineabase.calendario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CalendarioPantalla(calendario: Calendario) {
    val entradas = remember { calendario.todas() }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Calendario académico", style = MaterialTheme.typography.headlineSmall)
        if (entradas.isEmpty()) Text("Aún no hay fechas registradas.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(entradas) { e -> Text("${e.fecha}${e.hora?.let { " $it" } ?: ""} · ${e.titulo} (${e.origen})") }
        }
    }
}
