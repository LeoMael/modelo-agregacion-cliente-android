package edu.ejemplo.nucleo.protocolo

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Manifiesto del servicio (contrato/manifiesto.schema.json). */
@Serializable
data class Manifiesto(
    @SerialName("contract_version") val versionContrato: String,
    val id: String,
    val nombre: String,
    val version: String,
    val publicador: Publicador,
    @SerialName("puntos_de_extension") val puntosDeExtension: List<PuntoDeExtension>,
    val ambitos: List<AmbitoDeclarado> = emptyList(),
    val eventos: EventosDeclarados = EventosDeclarados(),
    val red: Red,
) {
    fun declaraAmbito(nombre: String): Boolean = ambitos.any { it.ambito == nombre }
    fun motivoDe(nombre: String): String? = ambitos.firstOrNull { it.ambito == nombre }?.motivo
    fun publica(evento: String): Boolean = evento in eventos.publica
    fun suscribe(evento: String): Boolean = evento in eventos.suscribe
}

@Serializable
data class Publicador(val nombre: String, val tipo: String)

/** Un punto de extensión: menu, tarjeta o accion_contextual. */
@Serializable
data class PuntoDeExtension(
    val tipo: String,
    val titulo: String? = null,
    val activity: String? = null,
    val id: String? = null,
    val contexto: String? = null,
)

@Serializable
data class AmbitoDeclarado(val ambito: String, val motivo: String)

@Serializable
data class EventosDeclarados(
    val publica: List<String> = emptyList(),
    val suscribe: List<String> = emptyList(),
)

@Serializable
data class Red(
    @SerialName("requiere_internet") val requiereInternet: Boolean,
    val dominios: List<String> = emptyList(),
)

/** JSON del contrato: estricto con los tipos, sin aceptar campos desconocidos. */
val jsonContrato: Json = Json {
    ignoreUnknownKeys = false
    explicitNulls = false
    encodeDefaults = true
}
