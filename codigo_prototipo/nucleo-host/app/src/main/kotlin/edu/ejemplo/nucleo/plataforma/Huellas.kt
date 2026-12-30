package edu.ejemplo.nucleo.plataforma

import android.content.pm.PackageManager
import edu.ejemplo.nucleo.registro.huellaDesdeBytes
import java.security.MessageDigest

/** Huellas SHA-256 de los certificados con que está firmado un paquete instalado. */
@Suppress("DEPRECATION") // getPackageInfo(String, Int) sigue disponible; la variante nueva exige API 33
fun huellasDe(pm: PackageManager, paquete: String): Set<String> = try {
    val info = pm.getPackageInfo(paquete, PackageManager.GET_SIGNING_CERTIFICATES)
    val firma = info.signingInfo ?: return emptySet()
    val certificados = if (firma.hasMultipleSigners()) firma.apkContentsSigners else firma.signingCertificateHistory
    certificados.orEmpty().map { huellaDesdeBytes(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.toSet()
} catch (e: PackageManager.NameNotFoundException) {
    emptySet()
}
