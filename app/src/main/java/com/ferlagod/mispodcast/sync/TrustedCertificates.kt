/*
 * Mis Podcast - Gestor y reproductor libre de podcasts para Android
 * Copyright (C) 2026 ferlagod
 *
 * Este programa es software libre: puedes redistribuirlo y/o modificarlo
 * bajo los términos de la Licencia Pública General de GNU tal como fue
 * publicada por la Free Software Foundation, ya sea la versión 3 de la
 * Licencia, o (a tu elección) cualquier versión posterior.
 *
 * Este programa se distribuye con la esperanza de que sea útil,
 * pero SIN NINGUNA GARANTÍA; ni siquiera la garantía implícita de
 * COMERCIABILIDAD o IDONEIDAD PARA UN PROPÓSITO PARTICULAR.
 * Consulta la Licencia Pública General de GNU para más detalles.
 *
 * Deberías haber recibido una copia de la Licencia Pública General de GNU
 * junto con este programa. Si no es así, consulta <https://www.gnu.org/licenses/>.
 */

package com.ferlagod.mispodcast.sync

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Certificados en los que el usuario ha decidido confiar además de los del sistema: el de un
 * servidor con certificado autofirmado o la CA de su red doméstica.
 *
 * Solo se usan para la sincronización (no para descargar podcasts). Se guardan en formato DER en
 * el almacenamiento privado de la app. Un certificado añadido sirve como ancla de confianza: se
 * aceptan las conexiones cuya cadena termine en él, y el nombre del servidor se sigue comprobando.
 */
class TrustedCertificates(context: Context) {

    private val dir = File(context.applicationContext.filesDir, DIR_NAME)

    data class Info(
        val sha256: String,
        val subject: String,
        val issuer: String,
        val notAfter: Long,
        val selfSigned: Boolean
    )

    /** Cambia cada vez que se añade o quita un certificado (para rehacer el cliente HTTP). */
    val version: Int get() = VERSION.get()

    fun list(): List<X509Certificate> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(EXT) }
            ?.sortedBy { it.name }
            ?.mapNotNull { f -> runCatching { parse(f.readBytes()).firstOrNull() }.getOrNull() }
            .orEmpty()

    fun infos(): List<Info> = list().map { info(it) }

    fun add(cert: X509Certificate) {
        dir.mkdirs()
        File(dir, fingerprint(cert) + EXT).writeBytes(cert.encoded)
        VERSION.incrementAndGet()
    }

    fun remove(sha256: String) {
        File(dir, sha256.replace(":", "").lowercase() + EXT).delete()
        VERSION.incrementAndGet()
    }

    /**
     * [base] con un gestor de confianza que acepta lo que acepte el sistema y, además, las cadenas
     * que terminen en un certificado del usuario. Sin certificados propios devuelve [base] tal cual.
     */
    fun applyTo(base: OkHttpClient): OkHttpClient {
        val user = trustManagerFor(list()) ?: return base
        val trustManager = CompositeTrustManager(systemTrustManager(), user)
        val sslContext = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), SecureRandom()) }
        return base.newBuilder().sslSocketFactory(sslContext.socketFactory, trustManager).build()
    }

    companion object {
        private const val DIR_NAME = "trusted_certs"
        private const val EXT = ".der"
        private val VERSION = AtomicInteger(0)

        /** Lee uno o varios certificados en PEM (`-----BEGIN CERTIFICATE-----`) o DER. */
        fun parse(bytes: ByteArray): List<X509Certificate> {
            val factory = CertificateFactory.getInstance("X.509")
            val certs = factory.generateCertificates(ByteArrayInputStream(bytes)).filterIsInstance<X509Certificate>()
            if (certs.isEmpty()) throw CertificateException("No certificate found")
            return certs
        }

        fun fingerprint(cert: X509Certificate): String =
            MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }

        /** Huella legible: `AB:CD:…` en bloques de dos. */
        fun formatFingerprint(hex: String): String = hex.uppercase().chunked(2).joinToString(":")

        fun info(cert: X509Certificate) = Info(
            sha256 = fingerprint(cert),
            subject = cert.subjectX500Principal.name,
            issuer = cert.issuerX500Principal.name,
            notAfter = cert.notAfter.time,
            selfSigned = cert.subjectX500Principal == cert.issuerX500Principal
        )

        fun systemTrustManager(): X509TrustManager {
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(null as KeyStore?)
            return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        }

        fun trustManagerFor(certs: List<X509Certificate>): X509TrustManager? {
            if (certs.isEmpty()) return null
            val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null, null) }
            certs.forEachIndexed { i, c -> store.setCertificateEntry("user-$i", c) }
            val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            factory.init(store)
            return factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        }

        /**
         * Obtiene la cadena de certificados que presenta [url] sin confiar en ella ni enviar nada:
         * solo se hace el saludo TLS. Sirve para enseñar al usuario la huella del certificado de un
         * servidor autofirmado y que decida si confía en él.
         *
         * @return la cadena (el primero es el del servidor), o null si [client] ya confía en ella.
         */
        suspend fun fetchUntrustedChain(client: OkHttpClient, url: String): List<X509Certificate>? = withContext(Dispatchers.IO) {
            val uri = URI(url.trim())
            val host = uri.host ?: return@withContext null
            val port = if (uri.port > 0) uri.port else 443

            try {
                client.newCall(Request.Builder().url(url).head().build()).execute().close()
                return@withContext null
            } catch (_: SSLHandshakeException) {
                // Seguimos: hay que enseñar la cadena.
            } catch (e: Exception) {
                if (e.cause !is SSLHandshakeException && e !is javax.net.ssl.SSLPeerUnverifiedException) throw e
            }

            var captured: Array<X509Certificate>? = null
            // Rechaza siempre: solo lee la cadena para enseñar su huella, nunca envía datos por ella.
            val capturing = @SuppressLint("CustomX509TrustManager") object : X509TrustManager {
                @SuppressLint("TrustAllX509TrustManager")
                override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
                    @Suppress("UNCHECKED_CAST")
                    captured = chain as Array<X509Certificate>
                    throw CertificateException("captured")
                }
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf(capturing), SecureRandom()) }
            try {
                (ssl.socketFactory.createSocket(host, port) as SSLSocket).use { socket ->
                    socket.soTimeout = 15_000
                    // SNI solo con nombres: no admite direcciones IP.
                    if (host.any { it.isLetter() } && !host.contains(':')) {
                        runCatching {
                            val params = socket.sslParameters
                            params.serverNames = listOf(javax.net.ssl.SNIHostName(host))
                            socket.sslParameters = params
                        }
                    }
                    socket.startHandshake()
                }
            } catch (_: Exception) {
                // Esperado: el gestor de confianza rechaza la conexión tras capturar la cadena.
            }
            captured?.toList()
        }
    }
}

/**
 * Acepta una cadena si la valida el sistema o, si no, alguno de los certificados del usuario.
 * Ambos son gestores estándar de la plataforma: aquí no se relaja ninguna comprobación.
 */
@SuppressLint("CustomX509TrustManager")
class CompositeTrustManager(
    private val system: X509TrustManager,
    private val user: X509TrustManager?
) : X509TrustManager {

    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
        system.checkClientTrusted(chain, authType)

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
        try {
            system.checkServerTrusted(chain, authType)
        } catch (systemError: CertificateException) {
            val userManager = user ?: throw systemError
            try {
                userManager.checkServerTrusted(chain, authType)
            } catch (_: CertificateException) {
                throw systemError
            }
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> =
        system.acceptedIssuers + (user?.acceptedIssuers ?: emptyArray())
}
