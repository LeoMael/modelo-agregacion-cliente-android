package edu.ejemplo.nucleo.plataforma

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.os.Build
import edu.ejemplo.nucleo.protocolo.Contrato
import edu.ejemplo.nucleo.registro.FuenteDeServicios
import edu.ejemplo.nucleo.registro.ServicioInstalado

/**
 * Puerto de descubrimiento sobre el PackageManager: lista los componentes que responden
 * a la acción del contrato y lee su manifiesto desde los recursos del servicio.
 */
class DescubridorAndroid(private val contexto: Context) : FuenteDeServicios {

    override fun instalados(): List<ServicioInstalado> {
        val pm = contexto.packageManager
        val intento = Intent(Contrato.ACCION_SERVICIO)
        val encontrados: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentServices(intento, PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(intento, PackageManager.GET_META_DATA)
        }
        return encontrados.mapNotNull { ri ->
            val si = ri.serviceInfo ?: return@mapNotNull null
            if (!si.exported) return@mapNotNull null
            ServicioInstalado(
                paquete = si.packageName,
                componente = ComponentName(si.packageName, si.name).flattenToString(),
                manifiestoJson = leerManifiesto(pm, si),
                huellas = huellasDe(pm, si.packageName),
            )
        }
    }

    private fun leerManifiesto(pm: PackageManager, si: ServiceInfo): String? = runCatching {
        val recurso = si.metaData?.getInt(Contrato.META_MANIFIESTO, 0) ?: 0
        if (recurso == 0) return null
        val texto = pm.getResourcesForApplication(si.applicationInfo)
            .openRawResource(recurso).bufferedReader().use { it.readText() }
        texto.takeIf { it.length <= TAMANO_MAXIMO }
    }.getOrNull()

    private companion object { const val TAMANO_MAXIMO = 64 * 1024 }
}
