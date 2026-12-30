package edu.ejemplo.nucleo.registro

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class CatalogoTest {
    @Test
    fun `normaliza la huella con y sin dos puntos`() {
        val h = "ab" + "01".repeat(31)
        assertEquals("AB:" + List(31) { "01" }.joinToString(":"), normalizarHuella(h))
    }

    @Test
    fun `un servicio suspendido no está aprobado`() {
        val c = Catalogo(1, "2026-10-16T00:00:00Z", listOf(EntradaCatalogo("a.b", listOf("AA"), "suspendido")))
        assertFalse(c.aprueba("a.b", setOf("AA")))
    }

    @Test
    fun `convierte bytes en huella`() {
        assertEquals("00:FF", huellaDesdeBytes(byteArrayOf(0, -1)))
    }
}
