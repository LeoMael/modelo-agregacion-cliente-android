package edu.ejemplo.lineabase.biblioteca

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Vista completa del módulo: préstamos del estudiante. */
@Composable
fun BibliotecaPantalla(biblioteca: Biblioteca, nombre: String) {
    var prestamos by remember { mutableStateOf<List<Prestamo>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        prestamos = withContext(Dispatchers.IO) { biblioteca.prestamos() }
        if (prestamos == null) error = "Sin conexión con el servidor de la biblioteca."
    }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Biblioteca", style = MaterialTheme.typography.headlineSmall)
        when {
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
            prestamos == null -> Text("Cargando…")
            else -> {
                Text("Préstamos de $nombre")
                if (prestamos!!.isEmpty()) Text("No tienes préstamos vigentes.")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(prestamos!!) { p ->
                        Text("${p.titulo} · vence ${p.vence}" + if (p.vencePronto()) " (pronto)" else "")
                    }
                }
            }
        }
    }
}
