package edu.ejemplo.kit.anfitrion

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Pantalla de consentimiento simulada (contrato §6). Exige que se abra esperando un resultado. */
class ConsentimientoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val llamador = callingActivity?.packageName
        val ambito = intent.getStringExtra("ambito")
        if (llamador == null) {
            Bitacora.violacion("la pantalla de consentimiento se abrió sin esperar resultado (usar registerForActivityResult)")
            finish(); return
        }
        val servicio = descubrir(this).firstOrNull { it.paquete == llamador }
        val motivo = motivoDe(servicio?.manifiesto, ambito ?: "")
        if (servicio == null || ambito == null || motivo == null) {
            Bitacora.violacion("$llamador pidió consentimiento para un ámbito no declarado ($ambito)")
            setResult(Activity.RESULT_CANCELED); finish(); return
        }
        setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("¿Permitir a ${servicio.manifiesto?.get("nombre") ?: llamador} usar $ambito?")
                        Text("Motivo declarado: $motivo")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { decidir(llamador, ambito, false) }) { Text("No permitir") }
                            Button(onClick = { decidir(llamador, ambito, true) }) { Text("Permitir") }
                        }
                    }
                }
            }
        }
    }

    private fun decidir(paquete: String, ambito: String, concedido: Boolean) {
        Consentimientos.guardar(paquete, ambito, concedido)
        Bitacora.info("consentimiento de $paquete para $ambito: ${if (concedido) "concedido" else "negado"}")
        setResult(if (concedido) Activity.RESULT_OK else Activity.RESULT_CANCELED)
        finish()
    }
}
