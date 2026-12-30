package edu.ejemplo.nucleo.broker

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class SeudonimoTest {

    // Clave de seudónimos que el servidor simulado entrega a E-001 en desarrollo:
    // HMAC-SHA256("solo-para-desarrollo", "E-001"). El mismo vector está en vps/servidor (ServidorTest).
    private val claveE001 = "57d5816d67b39ef5cf74c57c7f9ee480d2659afc4a983be7871fdb4998dd128b"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `coincide con el vector compartido con el servidor`() {
        assertEquals(
            "972ab10175fe5ecdb2750cc930e24022e16541fd1674bd8b1f51a8782f84d450",
            Seudonimo.calcular(claveE001, "E-001", "edu.ejemplo.servicio.biblioteca"),
        )
    }

    @Test
    fun `cada servicio recibe un identificador distinto`() {
        assertNotEquals(
            Seudonimo.calcular(claveE001, "E-001", "edu.ejemplo.servicio.biblioteca"),
            Seudonimo.calcular(claveE001, "E-001", "pe.alquilaya.servicio"),
        )
    }
}
