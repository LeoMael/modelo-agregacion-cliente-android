package edu.ejemplo.nucleo.plataforma

import android.os.Bundle
import edu.ejemplo.nucleo.protocolo.Clave
import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Respuesta
import edu.ejemplo.nucleo.protocolo.comoMapa

/** Convierte una respuesta del contrato en el Bundle que viaja por el Messenger. */
fun Respuesta.comoBundle(): Bundle = Bundle().also { b ->
    comoMapa().forEach { (clave, valor) ->
        when (valor) {
            is Boolean -> b.putBoolean(clave, valor)
            else -> b.putString(clave, valor.toString())
        }
    }
}

fun errorComoBundle(codigo: CodigoError): Bundle = Respuesta.Error(codigo).comoBundle()

fun Bundle.esOk(): Boolean = getString(Clave.ESTADO) == "OK"
