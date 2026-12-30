package edu.ejemplo.lineabase

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import edu.ejemplo.lineabase.alquilaya.AlquilaYaPantalla
import edu.ejemplo.lineabase.biblioteca.BibliotecaPantalla
import edu.ejemplo.lineabase.calendario.CalendarioPantalla
import edu.ejemplo.lineabase.core.Tarea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Navegación de la línea base: cada pantalla de servicio está escrita aquí por su nombre. */
private enum class Pantalla { INICIO, BIBLIOTECA, CALENDARIO, ALQUILAYA }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val m = (application as LineaBaseApp).modulos
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { Raiz(m) } } }
    }
}

@Composable
private fun Raiz(m: Modulos) {
    var conSesion by remember { mutableStateOf(m.institucion.sesion != null) }
    var pantalla by remember { mutableStateOf(Pantalla.INICIO) }
    if (!conSesion) {
        InicioSesion(m) { conSesion = true }
        return
    }
    BackHandler(enabled = pantalla != Pantalla.INICIO) { pantalla = Pantalla.INICIO }
    when (pantalla) {
        Pantalla.INICIO -> Principal(m, abrir = { pantalla = it }, alCerrarSesion = { m.institucion.cerrarSesion(); conSesion = false })
        Pantalla.BIBLIOTECA -> BibliotecaPantalla(m.biblioteca, m.institucion.sesion?.nombre ?: "")
        Pantalla.CALENDARIO -> CalendarioPantalla(m.calendario)
        Pantalla.ALQUILAYA -> AlquilaYaPantalla(m.alquilaYa)
    }
}

@Composable
private fun InicioSesion(m: Modulos, alIniciar: () -> Unit) {
    var usuario by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Aplicación (línea base)", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(usuario, { usuario = it }, label = { Text("Usuario") }, singleLine = true)
        OutlinedTextField(clave, { clave = it }, label = { Text("Clave") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            alcance.launch {
                withContext(Dispatchers.IO) { m.institucion.iniciarSesion(usuario.trim(), clave) }
                    .onSuccess { alIniciar() }
                    .onFailure { mensaje = "No se pudo iniciar sesión: ${it.message}" }
            }
        }) { Text("Ingresar") }
        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun Principal(m: Modulos, abrir: (Pantalla) -> Unit, alCerrarSesion: () -> Unit) {
    var tareas by remember { mutableStateOf<List<Tarea>>(emptyList()) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) { m.institucion.tareas() }
        if (r == null) aviso = "Sin conexión con el aula virtual." else {
            tareas = r
            avisarTareasNuevas(contexto, m, r)
        }
    }

    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Hola, ${m.institucion.sesion?.nombre ?: ""}", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = alCerrarSesion) { Text("Salir") }
            }
        }
        // Tarjetas: una línea por módulo, escrita a mano.
        item { Text("Inicio", style = MaterialTheme.typography.titleMedium) }
        item { TarjetaFija("Biblioteca", m.biblioteca.tarjeta().titulo, m.biblioteca.tarjeta().texto) }
        item { TarjetaFija("AlquilaYa", m.alquilaYa.tarjeta().titulo, m.alquilaYa.tarjeta().texto) }

        // Menú: un botón por módulo.
        item { Spacer(Modifier.height(8.dp)); Text("Servicios", style = MaterialTheme.typography.titleMedium) }
        item { OutlinedButton(onClick = { abrir(Pantalla.BIBLIOTECA) }, modifier = Modifier.fillMaxWidth()) { Text("Biblioteca") } }
        item { OutlinedButton(onClick = { abrir(Pantalla.CALENDARIO) }, modifier = Modifier.fillMaxWidth()) { Text("Calendario académico") } }
        item { OutlinedButton(onClick = { abrir(Pantalla.ALQUILAYA) }, modifier = Modifier.fillMaxWidth()) { Text("AlquilaYa") } }

        // Tareas del aula con la acción del módulo Calendario.
        item { Spacer(Modifier.height(8.dp)); Text("Tareas del aula virtual", style = MaterialTheme.typography.titleMedium) }
        aviso?.let { a -> item { Text(a, color = MaterialTheme.colorScheme.error) } }
        items(tareas, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(t.titulo, style = MaterialTheme.typography.titleSmall)
                    Text("${t.curso} · entrega ${t.entrega}")
                    TextButton(onClick = {
                        alcance.launch { aviso = withContext(Dispatchers.IO) { m.calendario.agregarTarea(t.id) } }
                    }) { Text("Agregar al calendario") }
                }
            }
        }
    }
}

@Composable
private fun TarjetaFija(modulo: String, titulo: String, texto: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(modulo, style = MaterialTheme.typography.labelMedium)
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(texto)
        }
    }
}

/** Equivalente de aula.tarea.creada: la aplicación llama directamente al módulo Calendario. */
private fun avisarTareasNuevas(contexto: Context, m: Modulos, tareas: List<Tarea>) {
    val prefs = contexto.getSharedPreferences("tareas", Context.MODE_PRIVATE)
    val conocidas = prefs.getStringSet("conocidas", null)
    if (conocidas != null) tareas.filter { it.id !in conocidas }.forEach { m.calendario.agregarTareaNueva(it.titulo, it.entrega) }
    prefs.edit().putStringSet("conocidas", tareas.map { it.id }.toSet()).apply()
}
