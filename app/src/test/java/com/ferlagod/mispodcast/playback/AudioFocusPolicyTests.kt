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
package com.ferlagod.mispodcast.playback

import androidx.media3.common.C
import com.ferlagod.mispodcast.data.preferences.NavigationPromptBehavior
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioFocusPolicyTests {

    // ExoPlayer pide el foco con setWillPauseWhenDucked(true) solo para contenido de voz
    @Test
    fun pausarUsaContenidoDeVoz() {
        val attrs = AudioFocusPolicy.audioAttributesFor(NavigationPromptBehavior.PAUSE)
        assertEquals(C.AUDIO_CONTENT_TYPE_SPEECH, attrs.contentType)
        assertEquals(C.USAGE_MEDIA, attrs.usage)
    }

    @Test
    fun atenuarNoUsaContenidoDeVoz() {
        val attrs = AudioFocusPolicy.audioAttributesFor(NavigationPromptBehavior.DUCK)
        assertEquals(C.AUDIO_CONTENT_TYPE_MUSIC, attrs.contentType)
        assertEquals(C.USAGE_MEDIA, attrs.usage)
    }

    @Test
    fun valorGuardadoDesconocidoVuelveAPausar() {
        assertEquals(NavigationPromptBehavior.PAUSE, NavigationPromptBehavior.fromName(null))
        assertEquals(NavigationPromptBehavior.PAUSE, NavigationPromptBehavior.fromName("OTRO"))
        assertEquals(NavigationPromptBehavior.DUCK, NavigationPromptBehavior.fromName("DUCK"))
    }
}
