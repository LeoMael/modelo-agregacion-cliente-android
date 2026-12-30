package edu.ejemplo.nucleo.broker

import edu.ejemplo.nucleo.protocolo.Ambito
import edu.ejemplo.nucleo.protocolo.CodigoError
import edu.ejemplo.nucleo.protocolo.Respuesta
import edu.ejemplo.nucleo.registro.Registro
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * E5. Broker de capacidades: única vía para que un servicio obtenga identidad o datos
 * del estudiante (RA5). Orden de las verificaciones:
 * 1) servicio registrado y aprobado; 2) ámbito conocido; 3) ámbito declarado en su manifiesto;
 * 4) consentimiento; 5) sesión; 6) datos.
 */
class Broker(
    private val registro: Registro,
    private val consentimientos: AlmacenDeConsentimientos,
    private val sesion: ProveedorDeSesion,
    private val fuente: FuenteDeDatos,
) {
    fun pedirAmbito(paquete: String, huellas: Set<String>, nombreAmbito: String?, referencia: String?): Respuesta {
        val servicio = registro.buscar(paquete)
        if (servicio == null || !registro.estaAprobado(paquete, huellas)) return Respuesta.Error(CodigoError.NO_APROBADO)

        val ambito = Ambito.desde(nombreAmbito) ?: return Respuesta.Error(CodigoError.AMBITO_NO_DECLARADO)
        if (!servicio.manifiesto.declaraAmbito(ambito.nombre)) return Respuesta.Error(CodigoError.AMBITO_NO_DECLARADO)

        when (consentimientos.decision(paquete, ambito.nombre)) {
            null -> return Respuesta.Error(CodigoError.SIN_CONSENTIMIENTO, pedirConsentimiento = true)
            Decision.NEGADO -> return Respuesta.Error(CodigoError.SIN_CONSENTIMIENTO, pedirConsentimiento = false)
            Decision.CONCEDIDO -> Unit
        }

        val s = sesion.actual() ?: return Respuesta.Error(CodigoError.ERROR_INTERNO)
        val seudonimo = Seudonimo.calcular(s.claveSeudonimos, s.idEstudiante, paquete)

        val resultado = when (ambito) {
            Ambito.IDENTIDAD_BASICA -> ResultadoDatos.Ok(
                buildJsonObject {
                    put("id_seudonimo", seudonimo)
                    put("nombre", s.nombre)
                }.toString(),
            )
            Ambito.IDENTIDAD_TOKEN -> fuente.token(audiencia = paquete)
            Ambito.AULA_CURSOS_LEER -> fuente.cursos()
            Ambito.AULA_TAREAS_LEER -> fuente.tareas(referencia)
        }
        return when (resultado) {
            is ResultadoDatos.Ok -> Respuesta.Ok(resultado.json)
            ResultadoDatos.SinConexion -> Respuesta.Error(CodigoError.SIN_CONEXION)
            ResultadoDatos.NoEncontrado -> Respuesta.Error(CodigoError.NO_ENCONTRADO)
        }
    }

    /**
     * Pedido de la pantalla de consentimiento: solo procede si el servicio está aprobado
     * y declaró el ámbito. Devuelve el motivo a mostrar, o el error.
     */
    fun motivoParaConsentir(paquete: String, huellas: Set<String>, nombreAmbito: String?): Result<String> {
        val servicio = registro.buscar(paquete)
        if (servicio == null || !registro.estaAprobado(paquete, huellas)) return Result.failure(ErrorDeContrato(CodigoError.NO_APROBADO))
        val ambito = Ambito.desde(nombreAmbito) ?: return Result.failure(ErrorDeContrato(CodigoError.AMBITO_NO_DECLARADO))
        val motivo = servicio.manifiesto.motivoDe(ambito.nombre) ?: return Result.failure(ErrorDeContrato(CodigoError.AMBITO_NO_DECLARADO))
        return Result.success(motivo)
    }

    fun registrarDecision(paquete: String, nombreAmbito: String, decision: Decision) =
        consentimientos.guardar(paquete, nombreAmbito, decision)
}

class ErrorDeContrato(val codigo: CodigoError) : Exception(codigo.name)
