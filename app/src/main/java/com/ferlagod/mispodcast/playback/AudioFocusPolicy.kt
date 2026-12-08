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

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import com.ferlagod.mispodcast.data.preferences.NavigationPromptBehavior

/**
 * Atributos de audio del reproductor según lo que el usuario quiere que pase con las indicaciones
 * de navegación (Google Maps, Waze… en el móvil o en Android Auto).
 *
 * Esas apps piden el foco con `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, que nos llega como
 * `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`. ExoPlayer gestiona el foco ([AudioAttributes] con
 * `handleAudioFocus = true`) y decide con el tipo de contenido:
 * - [C.AUDIO_CONTENT_TYPE_SPEECH]: pide el foco con `setWillPauseWhenDucked(true)`, pausa durante
 *   la indicación y reanuda al recuperar el foco. El sistema, además, nunca atenúa a la fuerza
 *   un reproductor de voz (perder palabras de un podcast es peor que una pausa de dos segundos).
 * - [C.AUDIO_CONTENT_TYPE_MUSIC]: `setWillPauseWhenDucked(false)`; el sistema (o ExoPlayer, al 20 %)
 *   baja el volumen y la reproducción sigue.
 *
 * Una pérdida transitoria no atenuable (`AUDIOFOCUS_LOSS_TRANSIENT`: llamadas, asistente) pausa y
 * reanuda siempre, sea cual sea la opción.
 */
internal object AudioFocusPolicy {

    fun audioAttributesFor(behavior: NavigationPromptBehavior): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(
                when (behavior) {
                    NavigationPromptBehavior.PAUSE -> C.AUDIO_CONTENT_TYPE_SPEECH
                    NavigationPromptBehavior.DUCK -> C.AUDIO_CONTENT_TYPE_MUSIC
                }
            )
            .build()
}
