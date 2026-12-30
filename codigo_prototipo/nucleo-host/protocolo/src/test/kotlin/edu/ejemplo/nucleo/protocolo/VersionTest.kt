package edu.ejemplo.nucleo.protocolo

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VersionTest {
    @Test fun `misma version es compatible`() = assertTrue(Version.compatible("0.2", "0.2"))
    @Test fun `menor inferior es compatible`() = assertTrue(Version.compatible("0.1", "0.2"))
    @Test fun `menor superior no es compatible`() = assertFalse(Version.compatible("0.3", "0.2"))
    @Test fun `mayor distinta no es compatible`() = assertFalse(Version.compatible("1.0", "0.2"))
    @Test fun `formato invalido no es compatible`() = assertFalse(Version.compatible("0.2.1", "0.2"))
}
