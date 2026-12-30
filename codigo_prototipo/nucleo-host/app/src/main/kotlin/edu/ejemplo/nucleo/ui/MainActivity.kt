package edu.ejemplo.nucleo.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import edu.ejemplo.nucleo.Contenedor
import edu.ejemplo.nucleo.NucleoApp
import edu.ejemplo.nucleo.broker.Decision
import edu.ejemplo.nucleo.broker.ResultadoDatos
import edu.ejemplo.nucleo.plataforma.esOk
import edu.ejemplo.nucleo.protocolo.Clave
import edu.ejemplo.nucleo.protocolo.Contrato
import edu.ejemplo.nucleo.protocolo.Operacion
import edu.ejemplo.nucleo.protocolo.PuntoDeExtension
import edu.ejemplo.nucleo.registro.EstadoServicio
import edu.ejemplo.nucleo.registro.ServicioRegistrado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Aplicación base. Las pantallas no conocen a ningún servicio: dibujan los puntos de extensión
 * que declaran los servicios registrados (menú, tarjetas y acciones contextuales).
 */
class MainActivity : ComponentActivity() {
    /** Cambia en cada onResume: la lista de permisos se vuelve a leer al volver de la pantalla de consentimiento. */
    private val reanudaciones = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = (application as NucleoApp).contenedor
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { Raiz(c, reanudaciones.intValue) } } }
    }

    override fun onResume() {
        super.onResume()
        reanudaciones.intValue++
        (application as NucleoApp).contenedor.redescubrir()
    }
}

@Serializable
private data class Tarea(val id: String, val titulo: String, val entrega: String, val curso: String, val descripcion: String? = null)

@Serializable
private data class Tareas(val tareas: List<Tarea>)

@Serializable
private data class DatosTarjeta(val titulo: String, val texto: String, val accion: String? = null)

private val json = Json { ignoreUnknownKeys = true }

@Composable
private fun Raiz(c: Contenedor, reanudacion: Int) {
    var conSesion by remember { mutableStateOf(c.cliente.actual() != null) }
    if (!conSesion) {
        PantallaInicioSesion(c) { conSesion = true }
    } else {
        PantallaPrincipal(c, reanudacion) {
            c.cliente.cerrarSesion(); c.almacenSesion.borrar(); conSesion = false
        }
    }
}

@Composable
private fun PantallaInicioSesion(c: Contenedor, alIniciar: () -> Unit) {
    var usuario by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Aplicación base", style = MaterialTheme.typography.headlineSmall)
        Text("Inicio de sesión simulado (datos ficticios del servidor de pruebas).")
        OutlinedTextField(usuario, { usuario = it }, label = { Text("Usuario") }, singleLine = true)
        OutlinedTextField(clave, { clave = it }, label = { Text("Clave") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            alcance.launch {
                val r = withContext(Dispatchers.IO) { c.cliente.iniciarSesion(usuario.trim(), clave) }
                r.onSuccess { s ->
                    c.cliente.tokenActual()?.let { c.almacenSesion.guardar(it, s) }
                    c.redescubrir()
                    alIniciar()
                }.onFailure { mensaje = "No se pudo iniciar sesión: ${it.message}" }
            }
        }) { Text("Ingresar") }
        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun PantallaPrincipal(c: Contenedor, reanudacion: Int, alCerrarSesion: () -> Unit) {
    val servicios by c.servicios.collectAsState()
    var revocados by remember { mutableIntStateOf(0) }
    val revision by c.revisionPermisos.collectAsState()
    val permisos = remember(reanudacion, revocados, revision) { c.consentimientos.todas().toList() }
    var tareas by remember { mutableStateOf<List<Tarea>>(emptyList()) }
    var avisoTareas by remember { mutableStateOf<String?>(null) }
    val contexto = LocalContext.current

    LaunchedEffect(Unit) {
        val r = withContext(Dispatchers.IO) { c.cliente.tareas(null) }
        when (r) {
            is ResultadoDatos.Ok -> {
                tareas = json.decodeFromString(Tareas.serializer(), r.json).tareas
                publicarTareasNuevas(contexto, c, tareas)
            }
            else -> avisoTareas = "Sin conexión con el aula virtual."
        }
    }

    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Hola, ${c.cliente.actual()?.nombre ?: ""}", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = alCerrarSesion) { Text("Salir") }
            }
        }

        // Punto de extensión: tarjetas
        val conTarjeta = servicios.flatMap { s -> s.manifiesto.puntosDeExtension.filter { it.tipo == "tarjeta" }.map { s to it } }
        if (conTarjeta.isNotEmpty()) item { Text("Inicio", style = MaterialTheme.typography.titleMedium) }
        items(conTarjeta, key = { "${it.first.paquete}/${it.second.id}" }) { (s, p) -> TarjetaDeServicio(c, s, p) }

        // Punto de extensión: menú
        item { Spacer(Modifier.height(8.dp)); Text("Servicios", style = MaterialTheme.typography.titleMedium) }
        val conMenu = servicios.flatMap { s -> s.manifiesto.puntosDeExtension.filter { it.tipo == "menu" }.map { s to it } }
        if (conMenu.isEmpty()) item { Text("No hay servicios instalados y aprobados.") }
        items(conMenu, key = { "menu/${it.first.paquete}" }) { (s, p) ->
            OutlinedButton(onClick = { abrir(contexto, c, s, p, contextoExt = null, referencia = null) }, modifier = Modifier.fillMaxWidth()) {
                Text(p.titulo ?: s.manifiesto.nombre)
            }
        }

        // Función propia del núcleo con punto de extensión: acción contextual en cada tarea
        item { Spacer(Modifier.height(8.dp)); Text("Tareas del aula virtual", style = MaterialTheme.typography.titleMedium) }
        avisoTareas?.let { aviso -> item { Text(aviso, color = MaterialTheme.colorScheme.error) } }
        val acciones = servicios.flatMap { s -> s.manifiesto.puntosDeExtension.filter { it.tipo == "accion_contextual" && it.contexto == "aula.tarea" }.map { s to it } }
        items(tareas, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(t.titulo, style = MaterialTheme.typography.titleSmall)
                    Text("${t.curso} · entrega ${t.entrega}")
                    acciones.forEach { (s, p) ->
                        TextButton(onClick = { abrir(contexto, c, s, p, contextoExt = "aula.tarea", referencia = t.id) }) {
                            Text(p.titulo ?: s.manifiesto.nombre)
                        }
                    }
                }
            }
        }

        // Permisos (E5): decisiones de consentimiento guardadas; el estudiante puede revocarlas.
        // Sección funcional y mínima (sin diseño de interfaz, ADR-002).
        item { HorizontalDivider(); Text("Permisos concedidos", style = MaterialTheme.typography.titleMedium) }
        if (permisos.isEmpty()) item { Text("No hay permisos guardados.") }
        items(permisos, key = { (k, _) -> "p/${k.first}/${k.second}" }) { (k, decision) ->
            val (paquete, ambito) = k
            val nombre = servicios.firstOrNull { it.paquete == paquete }?.manifiesto?.nombre ?: paquete
            val estado = if (decision == Decision.CONCEDIDO.name) "concedido" else "negado"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("$nombre · $ambito · $estado", Modifier.weight(1f))
                TextButton(onClick = {
                    c.consentimientos.revocar(paquete, ambito)
                    c.bitacora.registrar("consentimiento_revocado", mapOf("servicio" to paquete, "ambito" to ambito))
                    revocados++
                }) { Text("Revocar") }
            }
        }

        // Diagnóstico: servicios rechazados por el registro (útil durante la experimentación)
        val rechazados = c.registro.rechazados()
        if (rechazados.isNotEmpty()) {
            item { HorizontalDivider(); Text("Servicios rechazados", style = MaterialTheme.typography.titleSmall) }
            items(rechazados, key = { "r/${it.paquete}" }) { Text("${it.paquete}: ${it.motivo}") }
        }
    }
}

@Composable
private fun TarjetaDeServicio(c: Contenedor, s: ServicioRegistrado, p: PuntoDeExtension) {
    var contenido by remember { mutableStateOf<DatosTarjeta?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(s.paquete, p.id) {
        val r = c.conector.pedir(s.paquete, s.componente, Operacion.OBTENER_TARJETA, Bundle().apply { putString(Clave.TARJETA, p.id) })
        if (r.esOk()) {
            contenido = runCatching { json.decodeFromString(DatosTarjeta.serializer(), r.getString(Clave.DATOS) ?: "") }.getOrNull()
            if (contenido == null) error = "Respuesta no válida"
        } else {
            error = r.getString(Clave.CODIGO)
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(s.manifiesto.nombre, style = MaterialTheme.typography.labelMedium)
            when {
                contenido != null -> {
                    Text(contenido!!.titulo, style = MaterialTheme.typography.titleSmall)
                    Text(contenido!!.texto)
                }
                // El fallo de un servicio se muestra solo en su espacio (RA6).
                error != null -> Text("Servicio no disponible ($error)", color = MaterialTheme.colorScheme.error)
                s.estado == EstadoServicio.NO_DISPONIBLE -> Text("Servicio no disponible")
                else -> Text("Cargando…")
            }
        }
    }
}

/** Vista completa o acción contextual: Intent explícito a la actividad declarada (contrato §8). */
private fun abrir(ctx: Context, c: Contenedor, s: ServicioRegistrado, p: PuntoDeExtension, contextoExt: String?, referencia: String?) {
    val actividad = p.activity ?: return
    val nombre = if (actividad.startsWith(".")) s.paquete + actividad else actividad
    val intento = Intent().setClassName(s.paquete, nombre)
        .putExtra(Clave.CONTRACT_VERSION, Contrato.VERSION)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (contextoExt != null) intento.putExtra(Clave.CONTEXTO, contextoExt)
    if (referencia != null) intento.putExtra(Clave.REFERENCIA, referencia)
    c.bitacora.registrar("apertura", mapOf("servicio" to s.paquete, "punto" to p.tipo))
    try {
        ctx.startActivity(intento)
    } catch (e: ActivityNotFoundException) {
        c.bitacora.registrar("apertura_fallida", mapOf("servicio" to s.paquete))
    } catch (e: SecurityException) {
        c.bitacora.registrar("apertura_fallida", mapOf("servicio" to s.paquete))
    }
}

/** Publica aula.tarea.creada para las tareas que el núcleo no había visto antes. */
private fun publicarTareasNuevas(contexto: Context, c: Contenedor, tareas: List<Tarea>) {
    val prefs = contexto.getSharedPreferences("tareas", Context.MODE_PRIVATE)
    val conocidas = prefs.getStringSet("conocidas", null)
    val actuales = tareas.map { it.id }.toSet()
    if (conocidas != null) {
        tareas.filter { it.id !in conocidas }.forEach { t ->
            val datos = buildJsonObject {
                put("id", t.id)
                put("titulo", t.titulo)
                put("entrega", t.entrega)
            }
            c.bus.publicarDelNucleo("aula.tarea.creada", datos.toString())
        }
    }
    prefs.edit().putStringSet("conocidas", actuales).apply()
}
