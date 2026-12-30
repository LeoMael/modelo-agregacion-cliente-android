package edu.ejemplo.vps

import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import java.util.Base64
import java.util.Date
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Seudónimos por servicio (contrato §9).
 * Cada estudiante recibe al iniciar sesión una clave propia derivada de la clave maestra:
 *   clave_estudiante = HMAC-SHA256(maestra, id_estudiante)
 *   seudonimo        = HMAC-SHA256(clave_estudiante, id_estudiante + ":" + id_servicio)
 * Así el núcleo puede calcular los seudónimos de SU estudiante, pero no los de otros.
 */
class Seudonimos(private val maestra: ByteArray) {
    fun claveDe(idEstudiante: String): ByteArray = hmac(maestra, idEstudiante)
    fun seudonimo(idEstudiante: String, idServicio: String): String =
        hmac(claveDe(idEstudiante), "$idEstudiante:$idServicio").joinToString("") { "%02x".format(it) }

    private fun hmac(clave: ByteArray, texto: String): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(clave, "HmacSHA256")) }.doFinal(texto.toByteArray())

    companion object {
        /** Clave maestra desde una variable de entorno (Base64) o, en desarrollo, una fija. */
        fun desdeEntorno(): Seudonimos {
            val b64 = System.getenv("CLAVE_SEUDONIMOS_B64")
            return Seudonimos(if (b64 != null) Base64.getDecoder().decode(b64) else "solo-para-desarrollo".toByteArray())
        }
    }
}

/**
 * Servidor de autorización simulado: emite JWT RS256 con audiencia = id del servicio
 * (nivel de identidad L1-verificable) y publica su clave pública en /.well-known/jwks.json.
 */
class EmisorDeTokens(private val clave: RSAKey, private val emisor: String) {

    val jwksPublico: String get() = JWKSet(clave.toPublicJWK()).toString()

    fun emitir(audiencia: String, sujeto: String, segundos: Long = DURACION_S): String {
        val ahora = Date()
        val afirmaciones = JWTClaimsSet.Builder()
            .issuer(emisor)
            .audience(audiencia)
            .subject(sujeto)
            .issueTime(ahora)
            .expirationTime(Date(ahora.time + segundos * 1000))
            .jwtID(UUID.randomUUID().toString())
            .build()
        val cabecera = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(clave.keyID).type(JOSEObjectType.JWT).build()
        return SignedJWT(cabecera, afirmaciones).apply { sign(RSASSASigner(clave)) }.serialize()
    }

    companion object {
        const val DURACION_S = 300L

        /** Carga la clave de un archivo JWK (variable RUTA_CLAVE_JWK) o genera una nueva. */
        fun desdeEntorno(emisor: String): EmisorDeTokens {
            val ruta = System.getenv("RUTA_CLAVE_JWK")
            val clave = if (ruta != null && File(ruta).exists()) {
                RSAKey.parse(File(ruta).readText())
            } else {
                RSAKeyGenerator(2048).keyUse(KeyUse.SIGNATURE).keyID(UUID.randomUUID().toString()).generate()
                    .also { nueva -> if (ruta != null) guardarPrivado(File(ruta), nueva.toJSONString()) }
            }
            return EmisorDeTokens(clave, emisor)
        }

        /** La clave privada solo debe poder leerla el usuario del servidor (permisos 600). */
        private fun guardarPrivado(archivo: File, texto: String) {
            archivo.writeText(texto)
            runCatching {
                Files.setPosixFilePermissions(archivo.toPath(), PosixFilePermissions.fromString("rw-------"))
            }
        }
    }
}

/**
 * Verificación que haría el servidor propio de un servicio: firma con la clave pública publicada,
 * emisor, audiencia (su propio id) y vigencia.
 */
class VerificadorDeTokens(jwks: String, private val emisor: String, private val audiencia: String) {
    private val claves = JWKSet.parse(jwks)

    /** Devuelve el sujeto (seudónimo) si el token es válido; null en otro caso. */
    fun verificar(token: String): String? = runCatching {
        val jwt = SignedJWT.parse(token)
        if (jwt.header.algorithm != JWSAlgorithm.RS256) return null
        val clave = claves.getKeyByKeyId(jwt.header.keyID) as? RSAKey ?: return null
        if (!jwt.verify(RSASSAVerifier(clave))) return null
        val a = jwt.jwtClaimsSet
        val vigente = a.expirationTime?.after(Date()) == true
        if (a.issuer != emisor || audiencia !in a.audience || !vigente) return null
        a.subject
    }.getOrNull()
}

/** Tokens de sesión opacos de la aplicación base (simulados, en memoria). */
class Sesiones {
    private val activas = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val azar = SecureRandom()

    fun abrir(idEstudiante: String): String {
        val token = ByteArray(32).also(azar::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
        activas[token] = idEstudiante
        return token
    }

    fun estudianteDe(cabecera: String?): String? {
        val token = cabecera?.removePrefix("Bearer ")?.trim() ?: return null
        return activas[token]
    }
}
