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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.X509Certificate
import java.util.UUID
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

/**
 * "Probar conexión": comprueba paso a paso lo que la sincronización necesita del servidor y
 * explica qué falla: DNS, certificados, credenciales, rutas WebDAV y servidores o proxies que no
 * respetan `If-Match` (necesario para no perder cambios entre dispositivos).
 *
 * Solo escribe un fichero temporal de prueba en la carpeta y lo borra al terminar.
 */
class ConnectionDiagnostics(private val http: OkHttpClient) {

    enum class Step { ADDRESS, REACH, AUTH, FOLDER, WRITE, CONDITIONAL }

    enum class Status { OK, WARNING, FAILED, SKIPPED }

    /** Problemas reconocibles; la interfaz los traduce a un mensaje con la solución. */
    enum class Issue {
        INVALID_URL,
        HTTP_NOT_LOCAL,
        HTTP_LOCAL,
        DNS,
        UNREACHABLE,
        TIMEOUT,
        CERT_UNTRUSTED,
        CERT_HOSTNAME,
        TLS_OTHER,
        AUTH,
        NOT_WEBDAV,
        PARENT_MISSING,
        HTTP_ERROR,
        NO_ETAG,
        IF_MATCH_IGNORED,
        IF_NONE_MATCH_IGNORED
    }

    data class StepResult(val step: Step, val status: Status, val issue: Issue? = null, val detail: String? = null)

    data class Report(
        val steps: List<StepResult>,
        /** Cadena del servidor si el certificado no es de confianza (para ofrecer confiar en él). */
        val untrustedChain: List<X509Certificate>? = null
    ) {
        val ok: Boolean get() = steps.none { it.status == Status.FAILED }
        val warnings: Int get() = steps.count { it.status == Status.WARNING }
    }

    private class HttpStatus(val code: Int) : Exception("HTTP $code")

    /**
     * @param folderUrl carpeta donde se guarda `sync_state.json` (se crea si no existe).
     */
    suspend fun run(folderUrl: String, username: String, password: String): Report = withContext(Dispatchers.IO) {
        val results = mutableListOf<StepResult>()
        fun skipRest(from: Step) {
            Step.entries.filter { it.ordinal >= from.ordinal && results.none { r -> r.step == it } }
                .forEach { results += StepResult(it, Status.SKIPPED) }
        }
        fun report(chain: List<X509Certificate>? = null) = Report(results.sortedBy { it.step.ordinal }, chain)

        // 1. Dirección
        val host = ServerUrl.host(folderUrl)
        when {
            host == null -> {
                results += StepResult(Step.ADDRESS, Status.FAILED, Issue.INVALID_URL)
                skipRest(Step.REACH); return@withContext report()
            }
            !ServerUrl.isAllowed(folderUrl) -> {
                results += StepResult(Step.ADDRESS, Status.FAILED, Issue.HTTP_NOT_LOCAL)
                skipRest(Step.REACH); return@withContext report()
            }
            !ServerUrl.isHttps(folderUrl) -> results += StepResult(Step.ADDRESS, Status.WARNING, Issue.HTTP_LOCAL)
            else -> results += StepResult(Step.ADDRESS, Status.OK, detail = host)
        }

        // 2. Conexión (DNS, TCP, TLS) sin credenciales
        try {
            http.newCall(Request.Builder().url(folderUrl).head().build())
                .execute().use { results += StepResult(Step.REACH, Status.OK, detail = it.protocol.toString()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val issue = networkIssue(e)
            val chain = if (issue == Issue.CERT_UNTRUSTED) {
                runCatching { TrustedCertificates.fetchUntrustedChain(http, folderUrl) }.getOrNull()
            } else null
            results += StepResult(Step.REACH, Status.FAILED, issue, e.localizedMessage)
            skipRest(Step.AUTH)
            return@withContext report(chain)
        }

        val auth = Credentials.basic(username.trim(), password.trim())

        // 3 y 4. Credenciales y carpeta
        try {
            val code = propfind(folderUrl, auth)
            when {
                code == 401 || code == 403 -> {
                    results += StepResult(Step.AUTH, Status.FAILED, Issue.AUTH, "HTTP $code")
                    skipRest(Step.FOLDER); return@withContext report()
                }
                code in 200..299 -> {
                    results += StepResult(Step.AUTH, Status.OK, detail = username.trim())
                    results += StepResult(Step.FOLDER, Status.OK, detail = folderUrl)
                }
                code == 404 -> {
                    results += StepResult(Step.AUTH, Status.OK, detail = username.trim())
                    val mk = mkcol(folderUrl, auth)
                    results += when {
                        mk in 200..299 -> StepResult(Step.FOLDER, Status.OK, detail = folderUrl)
                        mk == 409 -> StepResult(Step.FOLDER, Status.FAILED, Issue.PARENT_MISSING, "HTTP $mk")
                        mk == 401 || mk == 403 -> StepResult(Step.FOLDER, Status.FAILED, Issue.AUTH, "HTTP $mk")
                        mk == 405 || mk == 501 || mk == 400 -> StepResult(Step.FOLDER, Status.FAILED, Issue.NOT_WEBDAV, "HTTP $mk")
                        else -> StepResult(Step.FOLDER, Status.FAILED, Issue.HTTP_ERROR, "HTTP $mk")
                    }
                    if (mk !in 200..299) {
                        skipRest(Step.WRITE); return@withContext report()
                    }
                }
                code == 405 || code == 501 || code == 400 -> {
                    results += StepResult(Step.AUTH, Status.SKIPPED)
                    results += StepResult(Step.FOLDER, Status.FAILED, Issue.NOT_WEBDAV, "HTTP $code")
                    skipRest(Step.WRITE); return@withContext report()
                }
                else -> {
                    results += StepResult(Step.AUTH, Status.FAILED, Issue.HTTP_ERROR, "HTTP $code")
                    skipRest(Step.FOLDER); return@withContext report()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            results += StepResult(Step.AUTH, Status.FAILED, networkIssue(e), e.localizedMessage)
            skipRest(Step.FOLDER); return@withContext report()
        }

        // 5 y 6. Escritura y subidas condicionales, con un fichero temporal.
        val testUrl = "$folderUrl/.mispodcast-test-${UUID.randomUUID()}.tmp"
        var created = false
        try {
            val (putCode, putEtag) = put(testUrl, auth, "test", ifNoneMatch = true)
            if (putCode == 401 || putCode == 403) throw HttpStatus(putCode)
            if (putCode !in 200..299) throw HttpStatus(putCode)
            created = true
            val etag = putEtag ?: headEtag(testUrl, auth)
            results += if (etag == null) StepResult(Step.WRITE, Status.WARNING, Issue.NO_ETAG)
            else StepResult(Step.WRITE, Status.OK)

            // Una subida con un ETag que no es el actual debe rechazarse (412).
            val ifMatchRespected = put(testUrl, auth, "x", ifMatch = "\"mispodcast-wrong-etag\"").first == 412
            val ifNoneMatchRespected = put(testUrl, auth, "y", ifNoneMatch = true).first == 412
            results += when {
                !ifMatchRespected -> StepResult(Step.CONDITIONAL, Status.WARNING, Issue.IF_MATCH_IGNORED)
                !ifNoneMatchRespected -> StepResult(Step.CONDITIONAL, Status.WARNING, Issue.IF_NONE_MATCH_IGNORED)
                else -> StepResult(Step.CONDITIONAL, Status.OK)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpStatus) {
            val step = Step.entries.first { s -> results.none { it.step == s } }
            val issue = if (e.code == 401 || e.code == 403) Issue.AUTH else Issue.HTTP_ERROR
            results += StepResult(step, Status.FAILED, issue, "HTTP ${e.code}")
        } catch (e: Exception) {
            results += StepResult(Step.entries.first { s -> results.none { it.step == s } }, Status.FAILED, networkIssue(e), e.localizedMessage)
        } finally {
            if (created) runCatching {
                http.newCall(Request.Builder().url(testUrl).delete().header("Authorization", auth).build()).execute().close()
            }
        }
        skipRest(Step.WRITE)
        report()
    }

    private fun propfind(url: String, auth: String): Int =
        http.newCall(
            Request.Builder().url(url)
                .method("PROPFIND", ByteArray(0).toRequestBody(null))
                .header("Depth", "0")
                .header("Authorization", auth)
                .build()
        ).execute().use { it.code }

    private fun mkcol(url: String, auth: String): Int =
        http.newCall(Request.Builder().url(url).method("MKCOL", null).header("Authorization", auth).build())
            .execute().use { it.code }

    private fun put(url: String, auth: String, body: String, ifMatch: String? = null, ifNoneMatch: Boolean = false): Pair<Int, String?> {
        val builder = Request.Builder().url(url)
            .put(body.toRequestBody(null))
            .header("Content-Type", "text/plain")
            .header("Authorization", auth)
        if (ifMatch != null) builder.header("If-Match", ifMatch)
        if (ifNoneMatch) builder.header("If-None-Match", "*")
        return http.newCall(builder.build()).execute().use { it.code to it.header("ETag") }
    }

    private fun headEtag(url: String, auth: String): String? =
        http.newCall(Request.Builder().url(url).head().header("Authorization", auth).build())
            .execute().use { if (it.isSuccessful) it.header("ETag") else null }

    companion object {
        fun networkIssue(e: Throwable): Issue {
            var cause: Throwable? = e
            while (cause != null) {
                when (cause) {
                    is UnknownHostException -> return Issue.DNS
                    is SSLPeerUnverifiedException -> return Issue.CERT_HOSTNAME
                    is SSLHandshakeException ->
                        return if (cause.cause is java.security.cert.CertificateException ||
                            cause.message?.contains("Trust anchor", ignoreCase = true) == true ||
                            cause.message?.contains("certification path", ignoreCase = true) == true
                        ) Issue.CERT_UNTRUSTED else Issue.TLS_OTHER
                    is javax.net.ssl.SSLException -> return Issue.TLS_OTHER
                    is SocketTimeoutException -> return Issue.TIMEOUT
                    is ConnectException, is NoRouteToHostException -> return Issue.UNREACHABLE
                }
                cause = cause.cause
            }
            return Issue.UNREACHABLE
        }
    }
}
