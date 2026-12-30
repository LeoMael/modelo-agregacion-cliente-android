package edu.ejemplo.nucleo.broker

import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Respuesta
import edu.ejemplo.nucleo.registro.AlmacenDeCatalogo
import edu.ejemplo.nucleo.registro.Registro
import edu.ejemplo.nucleo.registro.ServicioInstalado
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File

class BrokerTest {

    private val huella = "AA:" + List(31) { "01" }.joinToString(":")
    private val huellaTercero = "BB:" + List(31) { "02" }.joinToString(":")
    private fun manifiesto(n: String) = File("../../contrato/ejemplos/$n.json").readText()

    private val catalogo = """{"version":1,"actualizado":"2026-10-16T00:00:00Z","servicios":[
        {"paquete":"edu.ejemplo.servicio.biblioteca","huellas_sha256":["$huella"],"estado":"aprobado"},
        {"paquete":"edu.ejemplo.servicio.calendario","huellas_sha256":["$huella"],"estado":"aprobado"},
        {"paquete":"pe.alquilaya.servicio","huellas_sha256":["$huellaTercero"],"estado":"aprobado"}]}"""

    private class Consentimientos : AlmacenDeConsentimientos {
        val m = mutableMapOf<Pair<String, String>, Decision>()
        override fun decision(servicio: String, ambito: String) = m[servicio to ambito]
        override fun guardar(servicio: String, ambito: String, decision: Decision) { m[servicio to ambito] = decision }
        override fun olvidar(servicio: String) { m.keys.removeIf { it.first == servicio } }
    }

    private val datos = object : FuenteDeDatos {
        var enLinea = true
        override fun cursos() = ResultadoDatos.Ok("""{"cursos":[]}""")
        override fun tareas(referencia: String?) = when {
            !enLinea -> ResultadoDatos.SinConexion
            referencia == "T-1" -> ResultadoDatos.Ok("""{"tareas":[{"id":"T-1","titulo":"Informe","entrega":"2026-11-03","curso":"Física II"}]}""")
            else -> ResultadoDatos.NoEncontrado
        }
        override fun token(audiencia: String) = ResultadoDatos.Ok("""{"token":"x","tipo":"Bearer","expira_en":300}""")
    }

    private lateinit var registro: Registro
    private lateinit var consentimientos: Consentimientos
    private lateinit var broker: Broker

    @BeforeEach
    fun preparar() {
        registro = Registro(
            {
                listOf(
                    ServicioInstalado("edu.ejemplo.servicio.biblioteca", "b/.S", manifiesto("biblioteca"), setOf(huella)),
                    ServicioInstalado("edu.ejemplo.servicio.calendario", "c/.S", manifiesto("calendario"), setOf(huella)),
                    ServicioInstalado("pe.alquilaya.servicio", "a/.S", manifiesto("alquilaya"), setOf(huellaTercero)),
                )
            },
            { catalogo },
            object : AlmacenDeCatalogo { override fun guardar(json: String) {}; override fun leer(): String? = null },
        )
        registro.descubrir()
        consentimientos = Consentimientos()
        broker = Broker(registro, consentimientos, { Sesion("E-001", "Ana Quispe", "clave".toByteArray()) }, datos)
    }

    @Test
    fun `sin decisión previa pide consentimiento`() {
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huella), "aula.tareas.leer", "T-1")
        assertEquals(Respuesta.Error(CodigoError.SIN_CONSENTIMIENTO, pedirConsentimiento = true), r)
    }

    @Test
    fun `con consentimiento entrega la tarea`() {
        broker.registrarDecision("edu.ejemplo.servicio.calendario", "aula.tareas.leer", Decision.CONCEDIDO)
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huella), "aula.tareas.leer", "T-1")
        assertTrue(r is Respuesta.Ok && r.datos!!.contains("Informe"))
    }

    @Test
    fun `negado no vuelve a pedir consentimiento`() {
        broker.registrarDecision("edu.ejemplo.servicio.calendario", "aula.tareas.leer", Decision.NEGADO)
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huella), "aula.tareas.leer", "T-1")
        assertEquals(Respuesta.Error(CodigoError.SIN_CONSENTIMIENTO, pedirConsentimiento = false), r)
    }

    @Test
    fun `rechaza un ámbito no declarado (RA5)`() {
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huella), "identidad.basica", null)
        assertEquals(Respuesta.Error(CodigoError.AMBITO_NO_DECLARADO), r)
    }

    @Test
    fun `rechaza a un llamador con otra huella`() {
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huellaTercero), "aula.tareas.leer", "T-1")
        assertEquals(Respuesta.Error(CodigoError.NO_APROBADO), r)
    }

    @Test
    fun `sin conexión responde SIN_CONEXION y no inventa datos`() {
        broker.registrarDecision("edu.ejemplo.servicio.calendario", "aula.tareas.leer", Decision.CONCEDIDO)
        datos.enLinea = false
        val r = broker.pedirAmbito("edu.ejemplo.servicio.calendario", setOf(huella), "aula.tareas.leer", "T-1")
        assertEquals(Respuesta.Error(CodigoError.SIN_CONEXION), r)
    }

    @Test
    fun `el seudónimo cambia entre servicios para el mismo estudiante`() {
        val clave = "clave".toByteArray()
        assertNotEquals(
            Seudonimo.calcular(clave, "E-001", "edu.ejemplo.servicio.calendario"),
            Seudonimo.calcular(clave, "E-001", "pe.alquilaya.servicio"),
        )
    }

    @Test
    fun `identidad básica entrega el seudónimo y el nombre`() {
        broker.registrarDecision("edu.ejemplo.servicio.biblioteca", "identidad.basica", Decision.CONCEDIDO)
        val r = broker.pedirAmbito("edu.ejemplo.servicio.biblioteca", setOf(huella), "identidad.basica", null) as Respuesta.Ok
        assertTrue(r.datos!!.contains("Ana Quispe"))
        assertTrue(Regex("\"id_seudonimo\":\"[0-9a-f]{64}\"").containsMatchIn(r.datos!!))
    }

    @Test
    fun `AlquilaYa no recibe identidad básica porque no la declara (mínimo privilegio)`() {
        val r = broker.pedirAmbito("pe.alquilaya.servicio", setOf(huellaTercero), "identidad.basica", null)
        assertEquals(Respuesta.Error(CodigoError.AMBITO_NO_DECLARADO), r)
    }
}
