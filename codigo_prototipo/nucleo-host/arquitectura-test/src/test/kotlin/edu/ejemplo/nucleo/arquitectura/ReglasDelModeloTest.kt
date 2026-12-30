package edu.ejemplo.nucleo.arquitectura

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Reglas verificables del modelo sobre el núcleo.
 * RA1: el núcleo no depende de ningún servicio (ni en el código ni en la compilación).
 */
class ReglasDelModeloTest {

    private val paquetesDeServicios = listOf("edu.ejemplo.servicio", "pe.alquilaya")
    /** Konsist toma como raíz el repositorio; la regla se aplica solo a los archivos del núcleo. */
    private val raizNucleo = File("..").canonicalPath + File.separator
    private fun archivosDelNucleo() = Konsist.scopeFromProject().files.filter { it.path.startsWith(raizNucleo) }

    private val modulosDeLogica = listOf("protocolo", "registro", "broker", "eventos", "ciclo-vida", "aula")

    @Test
    fun `RA1 - ningún archivo del núcleo importa código de un servicio`() {
        val archivos = archivosDelNucleo()
        assertTrue(archivos.size > 20, "el alcance no encontró los archivos del núcleo")
        archivos.assertFalse { archivo ->
            archivo.imports.any { i -> paquetesDeServicios.any { i.name.startsWith(it) } }
        }
    }

    @Test
    fun `RA1 - ninguna configuración de compilación del núcleo depende de un servicio`() {
        val raiz = File("..")
        val configuraciones = raiz.walkTopDown()
            .filter { it.name == "build.gradle.kts" || it.name == "settings.gradle.kts" || it.name == "libs.versions.toml" }
            .filterNot { it.path.contains("/build/") }
            .toList()
        assertTrue(configuraciones.isNotEmpty())
        val prohibido = Regex("""servicios/|includeBuild|edu\.ejemplo\.servicio|pe\.alquilaya|:feature:""")
        configuraciones.forEach { f ->
            val lineas = f.readLines().filterNot { it.trim().startsWith("//") }
            assertTrue(lineas.none { prohibido.containsMatchIn(it) }, "dependencia prohibida en ${f.path}")
        }
    }

    @Test
    fun `la lógica de los elementos no depende de Android`() {
        modulosDeLogica.forEach { modulo ->
            Konsist.scopeFromModule(modulo).files.assertFalse { archivo ->
                archivo.imports.any { it.name.startsWith("android.") || it.name.startsWith("androidx.") }
            }
        }
    }

    @Test
    fun `el protocolo no depende de los demás módulos del núcleo`() {
        Konsist.scopeFromModule("protocolo").files.assertFalse { archivo ->
            archivo.imports.any { it.name.startsWith("edu.ejemplo.nucleo.") && !it.name.startsWith("edu.ejemplo.nucleo.protocolo") }
        }
    }

    @Test
    fun `el registro no depende del broker, los eventos ni el ciclo de vida`() {
        Konsist.scopeFromModule("registro").files.assertFalse { archivo ->
            archivo.imports.any { i ->
                listOf("broker", "eventos", "ciclovida").any { i.name.startsWith("edu.ejemplo.nucleo.$it") }
            }
        }
    }
}
