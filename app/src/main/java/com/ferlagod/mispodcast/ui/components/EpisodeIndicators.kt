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

package com.ferlagod.mispodcast.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.data.local.entities.EpisodeEntity
import com.ferlagod.mispodcast.ui.theme.AccentRed

/**
 * Estado del episodio como indicadores pasivos (no son botones): en cola y favorito. Las acciones
 * están en los gestos de deslizar y en el menú de pulsación larga, así la fila no se llena de
 * iconos que se tocan sin querer.
 */
@Composable
fun EpisodeStatusIcons(inQueue: Boolean, isFavorite: Boolean, modifier: Modifier = Modifier) {
    if (!inQueue && !isFavorite) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (inQueue) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = stringResource(R.string.in_queue),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
        if (isFavorite) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.filter_favorites),
                tint = AccentRed,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Línea fina con lo escuchado de un episodio empezado (nada si no se ha empezado o ya terminó). */
@Composable
fun EpisodeProgressLine(episode: EpisodeEntity, modifier: Modifier = Modifier) {
    if (episode.isPlayed || episode.duration <= 0L || episode.currentPositionMs <= 0L) return
    LinearProgressIndicator(
        progress = { (episode.currentPositionMs.toFloat() / episode.duration.toFloat()).coerceIn(0f, 1f) },
        modifier = modifier
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        drawStopIndicator = {}
    )
}

/**
 * Acciones de la fila para el lector de pantalla, ya que cola, escuchado y favorito se manejan
 * con gestos: TalkBack las ofrece en su menú de acciones.
 */
@Composable
fun Modifier.episodeAccessibilityActions(
    inQueue: Boolean,
    isPlayed: Boolean,
    isFavorite: Boolean,
    onToggleQueue: () -> Unit,
    onTogglePlayed: () -> Unit,
    onToggleFavorite: () -> Unit
): Modifier {
    val queueLabel = stringResource(if (inQueue) R.string.remove_from_queue else R.string.add_to_queue)
    val playedLabel = stringResource(if (isPlayed) R.string.mark_as_unplayed else R.string.mark_as_played)
    val favoriteLabel = stringResource(if (isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite)
    return semantics {
        customActions = listOf(
            CustomAccessibilityAction(queueLabel) { onToggleQueue(); true },
            CustomAccessibilityAction(playedLabel) { onTogglePlayed(); true },
            CustomAccessibilityAction(favoriteLabel) { onToggleFavorite(); true }
        )
    }
}
