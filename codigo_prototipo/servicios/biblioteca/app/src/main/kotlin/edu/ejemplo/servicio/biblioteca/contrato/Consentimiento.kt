package edu.ejemplo.servicio.biblioteca.contrato

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred

/**
 * Pide el consentimiento al estudiante a través de la pantalla del núcleo (contrato §6).
 * Debe crearse antes de que la actividad esté en estado STARTED (por ejemplo, como propiedad).
 */
class SolicitudDeConsentimiento(actividad: ComponentActivity) {
    private var espera: CompletableDeferred<Boolean>? = null
    private val lanzador: ActivityResultLauncher<Intent> =
        actividad.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            espera?.complete(r.resultCode == Activity.RESULT_OK)
        }

    suspend fun pedir(ambito: String): Boolean {
        val e = CompletableDeferred<Boolean>().also { espera = it }
        lanzador.launch(
            Intent(Protocolo.ACCION_CONSENTIMIENTO)
                .setPackage(Protocolo.PAQUETE_NUCLEO)
                .putExtra(Protocolo.AMBITO, ambito),
        )
        return e.await()
    }
}

/** Pide un ámbito y, si hace falta, el consentimiento; luego repite el pedido una vez. */
suspend fun ClienteNucleo.pedirConConsentimiento(
    solicitud: SolicitudDeConsentimiento,
    ambito: String,
    referencia: String? = null,
): RespuestaNucleo {
    val primera = pedirAmbito(ambito, referencia)
    if (primera.ok || primera.codigo != "SIN_CONSENTIMIENTO" || !primera.pedirConsentimiento) return primera
    return if (solicitud.pedir(ambito)) pedirAmbito(ambito, referencia) else primera
}

/** Mensaje comprensible para cada código de error del contrato. */
fun mensajeDeError(codigo: String?): String = when (codigo) {
    "SIN_CONSENTIMIENTO" -> "No diste permiso para usar esos datos."
    "SIN_CONEXION" -> "No hay conexión a internet."
    "TIEMPO_AGOTADO" -> "La aplicación base no respondió a tiempo."
    "NUCLEO_NO_DISPONIBLE" -> "No se encontró la aplicación base."
    "NO_APROBADO" -> "Este servicio no está aprobado en la aplicación base."
    "NO_ENCONTRADO" -> "No se encontró el elemento solicitado."
    else -> "Ocurrió un error (${codigo ?: "desconocido"})."
}
