package edu.ejemplo.nucleo.aula

import edu.ejemplo.nucleo.broker.ResultadoDatos
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Base64

class ClienteVpsTest {
    private lateinit var servidor: MockWebServer
    private lateinit var cliente: ClienteVps

    @BeforeEach fun arrancar() {
        servidor = MockWebServer().also { it.start() }
        cliente = ClienteVps(servidor.url("/"))
    }

    @AfterEach fun detener() = servidor.shutdown()

    private fun login() {
        val clave = Base64.getEncoder().encodeToString("secreto".toByteArray())
        servidor.enqueue(MockResponse().setBody("""{"token_sesion":"abc","id_estudiante":"E-001","nombre":"Ana","clave_seudonimos":"$clave"}"""))
        cliente.iniciarSesion("ana", "1234").getOrThrow()
    }

    @Test fun `inicia sesión y envía el token en cada pedido`() {
        login()
        servidor.takeRequest()
        servidor.enqueue(MockResponse().setBody("""{"tareas":[]}"""))
        assertEquals(ResultadoDatos.Ok("""{"tareas":[]}"""), cliente.tareas(null))
        assertEquals("Bearer abc", servidor.takeRequest().getHeader("Authorization"))
        assertEquals("Ana", cliente.actual()!!.nombre)
    }

    @Test fun `404 se traduce en NoEncontrado`() {
        login(); servidor.takeRequest()
        servidor.enqueue(MockResponse().setResponseCode(404))
        assertEquals(ResultadoDatos.NoEncontrado, cliente.tareas("T-404"))
    }

    @Test fun `sin servidor se traduce en SinConexion`() {
        login(); servidor.takeRequest()
        servidor.shutdown()
        assertEquals(ResultadoDatos.SinConexion, cliente.cursos())
    }

    @Test fun `sin sesión no pide datos`() = assertEquals(ResultadoDatos.SinConexion, cliente.cursos())

    @Test fun `la referencia no puede alterar la ruta`() {
        login(); servidor.takeRequest()
        servidor.enqueue(MockResponse().setBody("""{"tareas":[]}"""))
        cliente.tareas("../../catalogo.json?x=1")
        assertTrue(servidor.takeRequest().path!!.startsWith("/aula/tareas/catalogojsonx1"))
    }

    @Test fun `catálogo inaccesible devuelve null`() {
        servidor.shutdown()
        assertNull(cliente.descargar())
    }
}
