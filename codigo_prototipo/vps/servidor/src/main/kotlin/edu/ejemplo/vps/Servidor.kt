package edu.ejemplo.vps

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Base64
import java.util.UUID

/** Configuración del servidor simulado. */
class Configuracion(
    val emisor: String,
    val datos: DatosSimulados,
    val catalogoJson: String,
    val seudonimos: Seudonimos,
    val tokens: EmisorDeTokens,
) {
    val sesiones = Sesiones()

    companion object {
        fun desdeEntorno(): Configuracion {
            val emisor = System.getenv("URL_PUBLICA") ?: "https://vps.ejemplo.org/"
            return Configuracion(
                emisor = emisor,
                datos = cargarDatos(),
                catalogoJson = cargarCatalogo(System.getenv("RUTA_CATALOGO")),
                seudonimos = Seudonimos.desdeEntorno(),
                tokens = EmisorDeTokens.desdeEntorno(emisor),
            )
        }
    }
}

fun main() {
    val puerto = System.getenv("PUERTO")?.toInt() ?: 8080
    embeddedServer(Netty, port = puerto, host = "0.0.0.0") { modulo(Configuracion.desdeEntorno()) }.start(wait = true)
}

@Serializable private data class PedidoLogin(val usuario: String, val clave: String)

@Serializable
private data class RespuestaLogin(
    @SerialName("token_sesion") val tokenSesion: String,
    @SerialName("id_estudiante") val idEstudiante: String,
    val nombre: String,
    @SerialName("clave_seudonimos") val claveSeudonimos: String,
)

@Serializable private data class PedidoToken(val audiencia: String)

@Serializable
private data class RespuestaToken(val token: String, val tipo: String = "Bearer", @SerialName("expira_en") val expiraEn: Long)

@Serializable private data class ListaCursos(val cursos: List<Curso>)
@Serializable private data class ListaTareas(val tareas: List<Tarea>)
@Serializable private data class ListaPrestamos(val prestamos: List<Prestamo>)
@Serializable private data class ListaCuartos(val cuartos: List<Cuarto>)

@Serializable
private data class PedidoVisita(@SerialName("cuarto_id") val cuartoId: String, val fecha: String, val hora: String)

@Serializable
private data class Visita(@SerialName("visita_id") val visitaId: String, val fecha: String, val hora: String, val direccion: String)

@Serializable private data class ErrorApi(val error: String)

const val ID_BIBLIOTECA = "edu.ejemplo.servicio.biblioteca"
const val ID_ALQUILAYA = "pe.alquilaya.servicio"

/**
 * Rutas del servidor simulado. Ningún servidor reúne ni transforma las respuestas de varios
 * servicios (RA4): /auth, /aula e /identidad simulan los sistemas de la institución;
 * /biblioteca y /alquilaya simulan los servidores propios de cada servicio.
 */
fun Application.modulo(cfg: Configuracion) {
    install(ContentNegotiation) { json(jsonServidor) }
    install(StatusPages) {
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorApi("pedido_invalido")) }
    }

    val catalogo = jsonServidor.decodeFromString(CatalogoMinimo.serializer(), cfg.catalogoJson)
    val verificadorAlquilaYa = VerificadorDeTokens(cfg.tokens.jwksPublico, cfg.emisor, ID_ALQUILAYA)

    fun estudiante(call: ApplicationCall): Estudiante? =
        cfg.sesiones.estudianteDe(call.request.headers[HttpHeaders.Authorization])
            ?.let { id -> cfg.datos.estudiantes.firstOrNull { it.id == id } }

    routing {
        get("/salud") { call.respondText("ok") }

        // ---- Sistemas simulados de la institución ----
        get("/catalogo.json") { call.respondText(cfg.catalogoJson, io.ktor.http.ContentType.Application.Json) }

        get("/.well-known/jwks.json") { call.respondText(cfg.tokens.jwksPublico, io.ktor.http.ContentType.Application.Json) }

        post("/auth/login") {
            val p = call.receive<PedidoLogin>()
            val e = cfg.datos.estudiantes.firstOrNull { it.usuario == p.usuario && it.clave == p.clave }
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorApi("credenciales_invalidas"))
            call.respond(
                RespuestaLogin(
                    tokenSesion = cfg.sesiones.abrir(e.id),
                    idEstudiante = e.id,
                    nombre = e.nombre,
                    claveSeudonimos = Base64.getEncoder().encodeToString(cfg.seudonimos.claveDe(e.id)),
                ),
            )
        }

        route("/aula") {
            get("/cursos") {
                val e = estudiante(call) ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorApi("sin_sesion"))
                call.respond(ListaCursos(e.cursos))
            }
            get("/tareas") {
                val e = estudiante(call) ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorApi("sin_sesion"))
                call.respond(ListaTareas(e.tareas))
            }
            get("/tareas/{id}") {
                val e = estudiante(call) ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorApi("sin_sesion"))
                val t = e.tareas.firstOrNull { it.id == call.parameters["id"] }
                    ?: return@get call.respond(HttpStatusCode.NotFound, ErrorApi("no_encontrado"))
                call.respond(ListaTareas(listOf(t)))
            }
        }

        // Token con audiencia = servicio. Solo para servicios aprobados del catálogo.
        post("/identidad/token") {
            val e = estudiante(call) ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorApi("sin_sesion"))
            val p = call.receive<PedidoToken>()
            if (catalogo.servicios.none { it.paquete == p.audiencia && it.estado == "aprobado" }) {
                return@post call.respond(HttpStatusCode.Forbidden, ErrorApi("audiencia_no_aprobada"))
            }
            val sujeto = cfg.seudonimos.seudonimo(e.id, p.audiencia)
            call.respond(RespuestaToken(cfg.tokens.emitir(p.audiencia, sujeto), expiraEn = EmisorDeTokens.DURACION_S))
        }

        // ---- Servidor propio del servicio Biblioteca (nivel L1-local: recibe el seudónimo) ----
        get("/biblioteca/prestamos/{seudonimo}") {
            val s = call.parameters["seudonimo"]
            val e = cfg.datos.estudiantes.firstOrNull { cfg.seudonimos.seudonimo(it.id, ID_BIBLIOTECA) == s }
                ?: return@get call.respond(HttpStatusCode.NotFound, ErrorApi("no_encontrado"))
            call.respond(ListaPrestamos(e.prestamos))
        }

        // ---- Servidor propio del servicio AlquilaYa (nivel L1-verificable: exige el token) ----
        get("/alquilaya/cuartos") { call.respond(ListaCuartos(cfg.datos.cuartos)) }

        post("/alquilaya/visitas") {
            val token = call.request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")?.trim()
            val sujeto = token?.let(verificadorAlquilaYa::verificar)
                ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorApi("token_invalido"))
            val p = call.receive<PedidoVisita>()
            val cuarto = cfg.datos.cuartos.firstOrNull { it.id == p.cuartoId }
                ?: return@post call.respond(HttpStatusCode.NotFound, ErrorApi("no_encontrado"))
            call.application.environment.log.info("Visita agendada por el sujeto ${sujeto.take(8)}…")
            call.respond(Visita(UUID.randomUUID().toString(), p.fecha, p.hora, cuarto.direccion))
        }
    }
}

@Serializable private data class CatalogoMinimo(val servicios: List<EntradaMinima>)
@Serializable private data class EntradaMinima(val paquete: String, val estado: String)
