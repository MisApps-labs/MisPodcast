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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Inicio de sesión de Nextcloud en el navegador ("Login Flow v2").
 *
 * 1. [start] pide al servidor una sesión de inicio y devuelve la dirección que hay que abrir en
 *    el navegador. Allí el usuario entra con su cuenta (también con 2FA o SSO) y autoriza la app.
 * 2. [poll] pregunta cada pocos segundos hasta que el servidor entrega una contraseña de
 *    aplicación nueva, exclusiva para este dispositivo y revocable desde Nextcloud.
 *
 * Referencia: https://docs.nextcloud.com/server/latest/developer_manual/client_apis/LoginFlow/
 */
class NextcloudLoginFlow(http: OkHttpClient) {

    /** Nunca se pasa de HTTPS a HTTP (ni al revés) por una redirección. */
    private val http: OkHttpClient = http.newBuilder().followSslRedirects(false).build()

    /** [server] es la dirección con la que se empezó: fija si se exige HTTPS (ver [secureUrl]). */
    data class Session(val server: String, val loginUrl: String, val pollEndpoint: String, val token: String)

    data class Result(val server: String, val loginName: String, val appPassword: String)

    /** El servidor no ofrece Login Flow v2 (no es Nextcloud, o es muy antiguo). */
    class NotSupportedException : Exception("Login Flow v2 not available")

    /** El servidor da una dirección sin cifrar por la que viajaría la contraseña. */
    class InsecureException : Exception("The server returned an unencrypted address")

    class HttpException(val code: Int) : Exception("Login flow failed ($code)")

    suspend fun start(serverUrl: String): Session = withContext(Dispatchers.IO) {
        val base = ServerUrl.normalizeNextcloud(serverUrl)
        require(ServerUrl.isAllowed(base)) { "Unencrypted HTTP is only allowed on the local network" }
        val request = Request.Builder()
            .url("$base/index.php/login/v2")
            .post(FormBody.Builder().build())
            .header("User-Agent", DEVICE_NAME)
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code == 404 || response.code == 405) throw NotSupportedException()
            if (!response.isSuccessful) throw HttpException(response.code)
            val json = try {
                JSONObject(response.body?.string().orEmpty())
            } catch (_: Exception) {
                throw NotSupportedException()
            }
            val poll = json.optJSONObject("poll") ?: throw NotSupportedException()
            Session(
                server = base,
                loginUrl = secureUrl(json.getString("login"), base),
                pollEndpoint = secureUrl(poll.getString("endpoint"), base),
                token = poll.getString("token")
            )
        }
    }

    /**
     * Espera a que el usuario autorice la app en el navegador. Se cancela con la corrutina.
     * El servidor invalida la sesión a los 20 minutos.
     */
    suspend fun poll(session: Session, intervalMs: Long = 2_000L, timeoutMs: Long = 20 * 60_000L): Result {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pollOnce(session)?.let { return it }
            delay(intervalMs)
        }
        throw java.util.concurrent.TimeoutException("Login flow expired")
    }

    private suspend fun pollOnce(session: Session): Result? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(session.pollEndpoint)
            .post(FormBody.Builder().add("token", session.token).build())
            .header("User-Agent", DEVICE_NAME)
            .build()
        try {
            http.newCall(request).execute().use { response ->
                // 404 mientras el usuario no ha terminado.
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body?.string().orEmpty())
                Result(
                    server = secureUrl(json.getString("server"), session.server).trimEnd('/'),
                    loginName = json.getString("loginName"),
                    appPassword = json.getString("appPassword")
                )
            }
        } catch (_: java.io.IOException) {
            // Un corte de red momentáneo no debe cancelar el inicio de sesión.
            null
        }
    }

    companion object {
        /**
         * Comprueba una dirección que da el servidor en la conexión con [base]. Por ellas viaja la
         * contraseña de aplicación, así que con un servidor HTTPS se exige HTTPS. Un proxy mal
         * configurado puede dar las direcciones con `http://`: si son del mismo servidor, se pasan
         * a HTTPS; si son de otro, se rechazan. Sin cifrar solo se admite en la red local, y si es
         * lo que escribió el usuario.
         */
        internal fun secureUrl(raw: String, base: String): String {
            val url = raw.toHttpUrlOrNull() ?: throw NotSupportedException()
            if (url.isHttps) return raw
            val server = base.toHttpUrlOrNull() ?: throw NotSupportedException()
            if (!server.isHttps) {
                if (ServerUrl.isAllowed(raw)) return raw
                throw InsecureException()
            }
            if (!url.host.equals(server.host, ignoreCase = true)) throw InsecureException()
            return url.newBuilder().scheme("https").port(server.port).build().toString()
        }

        /** Nombre con el que aparece el dispositivo en Nextcloud → Seguridad → Dispositivos. */
        val DEVICE_NAME: String = "Mis Podcast (${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL})"
            .replace(Regex("[^\\x20-\\x7E]"), "")
    }
}
