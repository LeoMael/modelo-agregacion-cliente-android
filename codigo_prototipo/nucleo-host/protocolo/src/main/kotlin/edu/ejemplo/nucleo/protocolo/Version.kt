package edu.ejemplo.nucleo.protocolo

/**
 * Versionado del contrato (MAYOR.MENOR): el núcleo acepta servicios con la misma
 * versión mayor y una versión menor igual o inferior a la suya.
 */
object Version {
    private val formato = Regex("""^(\d+)\.(\d+)$""")

    fun compatible(delServicio: String, delNucleo: String = Contrato.VERSION): Boolean {
        val s = formato.matchEntire(delServicio) ?: return false
        val n = formato.matchEntire(delNucleo) ?: return false
        val (sMayor, sMenor) = s.destructured
        val (nMayor, nMenor) = n.destructured
        return sMayor.toInt() == nMayor.toInt() && sMenor.toInt() <= nMenor.toInt()
    }
}
