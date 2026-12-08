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

package com.ferlagod.mispodcast.worker

/**
 * Texto breve y técnico del motivo por el que falló la actualización de un feed, para guardarlo
 * en la base de datos y mostrarlo en «Feeds con problemas».
 */
object FeedErrorText {
    private const val MAX_LENGTH = 200

    fun describe(e: Throwable): String {
        val text = when (e) {
            is java.net.UnknownHostException -> "DNS: ${e.message.orEmpty()}"
            is java.net.SocketTimeoutException -> "Timeout"
            is javax.net.ssl.SSLException -> "TLS: ${e.message.orEmpty()}"
            is org.xmlpull.v1.XmlPullParserException -> "XML: ${e.message.orEmpty()}"
            else -> e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        }
        return text.trim().take(MAX_LENGTH)
    }
}
