package edu.ejemplo.vps

import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class ServidorTest {

    private val emisor = "https://vps.ejemplo.org/"
    private val clave = RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID("prueba").generate()
    private val cfg = Configuracion(
        emisor = emisor,
        datos = cargarDatos(),
        catalogoJson = cargarCatalogo(null),
        seudonimos = Seudonimos("solo-para-desarrollo".toByteArray()),
        tokens = EmisorDeTokens(clave, emisor),
    )

    private fun prueba(bloque: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application { modulo(cfg) }
        bloque()
    }

    private fun objeto(texto: String): JsonObject = Json.parseToJsonElement(texto).jsonObject

    private suspend fun ApplicationTestBuilder.login(usuario: String = "ana", contrasena: String = "ana1234"): HttpResponse =
        client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"usuario":"$usuario","clave":"$contrasena"}""")
        }

    private suspend fun ApplicationTestBuilder.sesionDeAna(): JsonObject = objeto(login().bodyAsText())

    private suspend fun ApplicationTestBuilder.pedirToken(sesion: String, audiencia: String): HttpResponse =
        client.post("/identidad/token") {
            header(HttpHeaders.Authorization, "Bearer $sesion")
            contentType(ContentType.Application.Json)
            setBody("""{"audiencia":"$audiencia"}""")
        }

    @Test
    fun `login valido entrega sesion y clave de seudonimos propia del estudiante`() = prueba {
        val r = sesionDeAna()
        assertEquals("E-001", r["id_estudiante"]!!.jsonPrimitive.content)
        val claveRecibida = Base64.getDecoder().decode(r["clave_seudonimos"]!!.jsonPrimitive.content)
        assertEquals(cfg.seudonimos.claveDe("E-001").toList(), claveRecibida.toList())
        assertNotEquals(cfg.seudonimos.claveDe("E-002").toList(), claveRecibida.toList())
    }

    @Test
    fun `login con clave incorrecta responde 401`() = prueba {
        assertEquals(HttpStatusCode.Unauthorized, login("ana", "mal").status)
    }

    @Test
    fun `pedido mal formado responde 400`() = prueba {
        val r = client.post("/auth/login") { contentType(ContentType.Application.Json); setBody("{no es json") }
        assertEquals(HttpStatusCode.BadRequest, r.status)
    }

    @Test
    fun `aula exige sesion y solo devuelve datos del estudiante de la sesion`() = prueba {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/aula/tareas").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/aula/tareas") { header(HttpHeaders.Authorization, "Bearer inventado") }.status)

        val sesion = sesionDeAna()["token_sesion"]!!.jsonPrimitive.content
        val tareas = objeto(client.get("/aula/tareas") { header(HttpHeaders.Authorization, "Bearer $sesion") }.bodyAsText())
        assertEquals(listOf("T-101", "T-102"), tareas["tareas"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content })

        // Una tarea de otro estudiante no es visible.
        assertEquals(HttpStatusCode.NotFound, client.get("/aula/tareas/T-201") { header(HttpHeaders.Authorization, "Bearer $sesion") }.status)
        assertEquals(HttpStatusCode.OK, client.get("/aula/tareas/T-101") { header(HttpHeaders.Authorization, "Bearer $sesion") }.status)
    }

    @Test
    fun `token de identidad solo para audiencias aprobadas en el catalogo`() = prueba {
        val sesion = sesionDeAna()["token_sesion"]!!.jsonPrimitive.content
        assertEquals(HttpStatusCode.Forbidden, pedirToken(sesion, "pe.desconocido.servicio").status)
        assertEquals(HttpStatusCode.OK, pedirToken(sesion, ID_ALQUILAYA).status)
        assertEquals(HttpStatusCode.Unauthorized, pedirToken("inventado", ID_ALQUILAYA).status)
    }

    @Test
    fun `token emitido lleva como sujeto el seudonimo del servicio y lo verifica su servidor`() = prueba {
        val sesion = sesionDeAna()["token_sesion"]!!.jsonPrimitive.content
        val token = objeto(pedirToken(sesion, ID_ALQUILAYA).bodyAsText())["token"]!!.jsonPrimitive.content

        val jwks = client.get("/.well-known/jwks.json").bodyAsText()
        val sujeto = VerificadorDeTokens(jwks, emisor, ID_ALQUILAYA).verificar(token)
        assertEquals(cfg.seudonimos.seudonimo("E-001", ID_ALQUILAYA), sujeto)
        // Otro servicio no acepta un token que no es para él (audiencia).
        assertNull(VerificadorDeTokens(jwks, emisor, ID_BIBLIOTECA).verificar(token))
        // Un emisor distinto no se acepta.
        assertNull(VerificadorDeTokens(jwks, "https://otro.ejemplo.org/", ID_ALQUILAYA).verificar(token))
        // El JWKS publicado no contiene la parte privada.
        assertNull(objeto(jwks)["keys"]!!.jsonArray.first().jsonObject["d"])
    }

    @Test
    fun `AlquilaYa agenda visitas solo con un token valido`() = prueba {
        val sesion = sesionDeAna()["token_sesion"]!!.jsonPrimitive.content
        val token = objeto(pedirToken(sesion, ID_ALQUILAYA).bodyAsText())["token"]!!.jsonPrimitive.content
        val cuerpo = """{"cuarto_id":"Q-1","fecha":"2026-10-20","hora":"16:00"}"""

        val sinToken = client.post("/alquilaya/visitas") { contentType(ContentType.Application.Json); setBody(cuerpo) }
        assertEquals(HttpStatusCode.Unauthorized, sinToken.status)

        // Token firmado por otra clave (falsificado) con el mismo kid.
        val falsificado = EmisorDeTokens(RSAKeyGenerator(2048).keyID("prueba").generate(), emisor)
            .emitir(ID_ALQUILAYA, "cualquiera")
        val conFalso = client.post("/alquilaya/visitas") {
            header(HttpHeaders.Authorization, "Bearer $falsificado"); contentType(ContentType.Application.Json); setBody(cuerpo)
        }
        assertEquals(HttpStatusCode.Unauthorized, conFalso.status)

        // Token vencido.
        val vencido = cfg.tokens.emitir(ID_ALQUILAYA, "x", segundos = -1)
        val conVencido = client.post("/alquilaya/visitas") {
            header(HttpHeaders.Authorization, "Bearer $vencido"); contentType(ContentType.Application.Json); setBody(cuerpo)
        }
        assertEquals(HttpStatusCode.Unauthorized, conVencido.status)

        val valido = client.post("/alquilaya/visitas") {
            header(HttpHeaders.Authorization, "Bearer $token"); contentType(ContentType.Application.Json); setBody(cuerpo)
        }
        assertEquals(HttpStatusCode.OK, valido.status)
        assertEquals("Jr. Ejemplo 123", objeto(valido.bodyAsText())["direccion"]!!.jsonPrimitive.content)
    }

    @Test
    fun `biblioteca encuentra los prestamos por el seudonimo que calcula el nucleo`() = prueba {
        val claveAna = Base64.getDecoder().decode(sesionDeAna()["clave_seudonimos"]!!.jsonPrimitive.content)
        // Misma fórmula que edu.ejemplo.nucleo.broker.Seudonimo (contrato §9).
        val seudonimo = hmacHex(claveAna, "E-001:$ID_BIBLIOTECA")
        val r = objeto(client.get("/biblioteca/prestamos/$seudonimo").bodyAsText())
        assertEquals(2, r["prestamos"]!!.jsonArray.size)
        assertEquals(HttpStatusCode.NotFound, client.get("/biblioteca/prestamos/${"0".repeat(64)}").status)
        // El seudónimo de AlquilaYa no sirve en la biblioteca (no se pueden cruzar).
        val otro = hmacHex(claveAna, "E-001:$ID_ALQUILAYA")
        assertEquals(HttpStatusCode.NotFound, client.get("/biblioteca/prestamos/$otro").status)
    }

    @Test
    fun `vector de prueba compartido con el nucleo`() {
        // El mismo valor está fijado en nucleo-host/broker (SeudonimoTest) para detectar divergencias.
        assertEquals(VECTOR_SEUDONIMO, Seudonimos("solo-para-desarrollo".toByteArray()).seudonimo("E-001", ID_BIBLIOTECA))
    }

    private fun hmacHex(clave: ByteArray, texto: String): String =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(clave, "HmacSHA256")) }
            .doFinal(texto.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        const val VECTOR_SEUDONIMO = "972ab10175fe5ecdb2750cc930e24022e16541fd1674bd8b1f51a8782f84d450"
    }
}
