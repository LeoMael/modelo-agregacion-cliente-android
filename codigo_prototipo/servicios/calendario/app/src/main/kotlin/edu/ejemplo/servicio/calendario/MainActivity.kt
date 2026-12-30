package edu.ejemplo.servicio.calendario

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import edu.ejemplo.servicio.calendario.contrato.ModoDePrueba

/** Vista completa: el calendario del estudiante. */
class MainActivity : ComponentActivity() {
    private var entradas by mutableStateOf<List<Entrada>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ModoDePrueba.cargar(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Calendario académico", style = MaterialTheme.typography.headlineSmall)
                        if (entradas.isEmpty()) Text("Aún no hay fechas registradas.")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(entradas) { e ->
                                Text("${e.fecha}${e.hora?.let { " $it" } ?: ""} · ${e.titulo} (${e.origen})")
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        entradas = AlmacenCalendario(this).todas()
    }
}
