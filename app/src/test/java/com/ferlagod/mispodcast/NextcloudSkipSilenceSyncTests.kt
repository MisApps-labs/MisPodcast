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

import com.ferlagod.mispodcast.sync.NextcloudPodcastSettings
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextcloudSkipSilenceSyncTests {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; isLenient = true }

    @Test
    fun codificaLosTresEstados() {
        assertEquals("ON", NextcloudPodcastSettings.encodeSkipSilence(true))
        assertEquals("OFF", NextcloudPodcastSettings.encodeSkipSilence(false))
        assertEquals("GLOBAL", NextcloudPodcastSettings.encodeSkipSilence(null))
        assertEquals(true, NextcloudPodcastSettings(customSkipSilence = "ON").skipSilenceOverride())
        assertEquals(false, NextcloudPodcastSettings(customSkipSilence = "OFF").skipSilenceOverride())
        assertNull(NextcloudPodcastSettings(customSkipSilence = "GLOBAL").skipSilenceOverride())
    }

    @Test
    fun ajustesDeUnaVersionAnteriorConservanElValorLocal() {
        // JSON escrito por una versión sin el campo: no debe borrar la elección local
        val remote = json.decodeFromString(NextcloudPodcastSettings.serializer(), """{"customSpeed":1.5}""")
        assertNull(remote.customSkipSilence)
        val local = NextcloudPodcastSettings(customSpeed = 1.5f, customSkipSilence = "ON")
        assertEquals(local, remote.withSkipSilenceFallback(local))
    }

    @Test
    fun unRemotoQueSiConoceElCampoManda() {
        val remote = NextcloudPodcastSettings(customSkipSilence = "OFF")
        val local = NextcloudPodcastSettings(customSkipSilence = "ON")
        assertEquals("OFF", remote.withSkipSilenceFallback(local).customSkipSilence)
    }

    @Test
    fun globalCuentaComoSinTocar() {
        assertTrue(NextcloudPodcastSettings(customSkipSilence = "GLOBAL").isUntouched())
        assertTrue(NextcloudPodcastSettings().isUntouched())
    }
}
