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

package com.ferlagod.mispodcast

import com.ferlagod.mispodcast.sync.NextcloudSyncManager
import com.ferlagod.mispodcast.sync.ServerKind
import com.ferlagod.mispodcast.sync.ServerUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlTests {

    @Test
    fun nextcloudQuitaLaRutaWebDavPegada() {
        assertEquals("https://nube.ejemplo.com", ServerUrl.normalizeNextcloud("nube.ejemplo.com/remote.php/dav/files/ana/"))
        assertEquals("https://ejemplo.com/nextcloud", ServerUrl.normalizeNextcloud("https://ejemplo.com/nextcloud/remote.php/webdav"))
        assertEquals("https://nube.ejemplo.com", ServerUrl.normalizeNextcloud(" https://nube.ejemplo.com/ "))
    }

    @Test
    fun webDavRespetaLaCarpeta() {
        assertEquals("https://nas.local/dav/MisPodcast", ServerUrl.normalizeWebDav("nas.local/dav/MisPodcast/"))
    }

    @Test
    fun carpetaDeSincronizacionSegunElTipo() {
        assertEquals(
            "https://nube.ejemplo.com/remote.php/dav/files/ana/MisPodcast",
            NextcloudSyncManager.syncFolderUrl(ServerKind.NEXTCLOUD, "https://nube.ejemplo.com/remote.php/dav/files/ana", "ana")
        )
        assertEquals(
            "https://nas.ejemplo.com/webdav/podcasts",
            NextcloudSyncManager.syncFolderUrl(ServerKind.WEBDAV, "https://nas.ejemplo.com/webdav/podcasts/", "ana")
        )
    }

    @Test
    fun httpSoloEnLaRedLocal() {
        assertTrue(ServerUrl.isAllowed("http://192.168.1.20:8080"))
        assertTrue(ServerUrl.isAllowed("http://10.0.0.5"))
        assertTrue(ServerUrl.isAllowed("http://100.100.1.2")) // Tailscale
        assertTrue(ServerUrl.isAllowed("http://nas.local"))
        assertTrue(ServerUrl.isAllowed("http://nas"))
        assertTrue(ServerUrl.isAllowed("http://[fd00::1]:8080"))
        assertFalse(ServerUrl.isAllowed("http://nube.ejemplo.com"))
        assertFalse(ServerUrl.isAllowed("http://8.8.8.8"))
        assertFalse(ServerUrl.isAllowed("http://172.32.0.1"))
        assertTrue(ServerUrl.isAllowed("https://nube.ejemplo.com"))
    }

    @Test
    fun tipoDeServidorDesconocidoEsNextcloud() {
        assertEquals(ServerKind.NEXTCLOUD, ServerKind.fromKey(null))
        assertEquals(ServerKind.WEBDAV, ServerKind.fromKey("webdav"))
    }
}
