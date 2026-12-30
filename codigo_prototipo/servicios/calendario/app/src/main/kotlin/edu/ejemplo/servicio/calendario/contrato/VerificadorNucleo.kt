package edu.ejemplo.servicio.calendario.contrato

import android.content.Context
import android.content.pm.PackageManager
import edu.ejemplo.servicio.calendario.BuildConfig
import java.security.MessageDigest

/**
 * Verifica que un mensaje venga de la aplicación base (contrato §10): por el UID del remitente,
 * su paquete y la huella SHA-256 de su certificado, publicada en el contrato.
 * Si la huella aún no está configurada, solo la variante debug acepta el mensaje (desarrollo).
 */
object VerificadorNucleo {
    fun esNucleo(contexto: Context, uid: Int): Boolean {
        val pm = contexto.packageManager
        val paquetes = pm.getPackagesForUid(uid) ?: return false
        if (Protocolo.PAQUETE_NUCLEO !in paquetes) return false
        val esperada = BuildConfig.HUELLA_NUCLEO
        // Sin huella configurada solo se acepta en la variante debug; en release se rechaza.
        if (esperada.isBlank()) return BuildConfig.DEBUG
        return huellas(pm, Protocolo.PAQUETE_NUCLEO).any { it.equals(esperada, ignoreCase = true) }
    }

    @Suppress("DEPRECATION")
    private fun huellas(pm: PackageManager, paquete: String): Set<String> = try {
        val firma = pm.getPackageInfo(paquete, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return emptySet()
        val certificados = if (firma.hasMultipleSigners()) firma.apkContentsSigners else firma.signingCertificateHistory
        certificados.orEmpty().map { c ->
            MessageDigest.getInstance("SHA-256").digest(c.toByteArray()).joinToString(":") { "%02X".format(it) }
        }.toSet()
    } catch (e: PackageManager.NameNotFoundException) {
        emptySet()
    }
}
