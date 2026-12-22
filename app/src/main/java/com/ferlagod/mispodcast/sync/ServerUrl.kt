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

import java.net.URI

/** Tipo de servidor al que se conecta la cuenta de sincronización. */
enum class ServerKind(val key: String) {
    /** Nextcloud u ownCloud: la app calcula la ruta WebDAV a partir de la dirección del servidor. */
    NEXTCLOUD("nextcloud"),

    /** Cualquier servidor WebDAV: la dirección es directamente la carpeta donde guardar la sincronización. */
    WEBDAV("webdav");

    companion object {
        fun fromKey(key: String?): ServerKind = entries.firstOrNull { it.key == key } ?: NEXTCLOUD
    }
}

/** Limpieza y comprobación de la dirección del servidor que escribe el usuario. */
object ServerUrl {

    private val DAV_SUFFIXES = listOf("/remote.php/dav/files/", "/remote.php/webdav", "/remote.php/dav")

    /** Sufijos de nombres de equipo que solo existen dentro de una red local. */
    private val LOCAL_SUFFIXES = listOf(".local", ".lan", ".home", ".home.arpa", ".internal", ".localdomain")

    /** Añade `https://` si el usuario escribió solo el nombre del servidor. */
    fun withScheme(raw: String): String {
        val url = raw.trim()
        if (url.isEmpty()) return url
        return if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) url
        else "https://$url"
    }

    /**
     * Dirección base de Nextcloud. Si el usuario pegó la dirección WebDAV que muestra Nextcloud en
     * Archivos → Ajustes (`.../remote.php/dav/files/<usuario>/`), se queda solo con la del servidor:
     * la app ya calcula la ruta de su carpeta.
     */
    fun normalizeNextcloud(raw: String): String {
        val url = withScheme(raw).trimEnd('/')
        for (suffix in DAV_SUFFIXES) {
            val at = url.indexOf(suffix, ignoreCase = true)
            if (at >= 0) return url.substring(0, at)
        }
        return url
    }

    /** Para un servidor WebDAV genérico la dirección es la carpeta: solo se limpia. */
    fun normalizeWebDav(raw: String): String = withScheme(raw).trimEnd('/')

    fun normalize(kind: ServerKind, raw: String): String =
        if (kind == ServerKind.NEXTCLOUD) normalizeNextcloud(raw) else normalizeWebDav(raw)

    fun isHttps(url: String): Boolean = url.trim().startsWith("https://", ignoreCase = true)

    fun host(url: String): String? = try {
        URI(withScheme(url)).host?.lowercase()?.trim('[', ']')
    } catch (_: Exception) {
        null
    }

    /**
     * true si [host] solo es alcanzable dentro de una red local: `localhost`, direcciones privadas
     * (10/8, 172.16/12, 192.168/16, 100.64/10 de Tailscale/CGNAT, enlace local) o nombres como
     * `nas.local`. Es el único caso en el que la app acepta HTTP sin cifrar.
     */
    fun isLocalHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val h = host.lowercase().trim('[', ']')
        if (h == "localhost" || LOCAL_SUFFIXES.any { h.endsWith(it) }) return true
        if (!h.contains('.') && !h.contains(':')) return true // nombre corto de la red local ("nas")
        val parts = h.split('.')
        if (parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }) {
            val (a, b) = parts[0].toInt() to parts[1].toInt()
            return a == 10 || a == 127 ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 169 && b == 254) ||
                (a == 100 && b in 64..127)
        }
        if (h.contains(':')) {
            // IPv6: bucle local, ULA (fc00::/7) y enlace local (fe80::/10).
            return h == "::1" || h.startsWith("fc") || h.startsWith("fd") || h.startsWith("fe8") ||
                h.startsWith("fe9") || h.startsWith("fea") || h.startsWith("feb")
        }
        return false
    }

    /** ¿Se permite conectar a [url]? HTTPS siempre (y sin esquema se usa HTTPS); HTTP solo en la red local. */
    fun isAllowed(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return true
        return isLocalHost(host(trimmed))
    }
}
