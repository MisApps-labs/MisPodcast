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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.data.download.DownloadStatus
import com.ferlagod.mispodcast.data.local.entities.EpisodeEntity
import com.ferlagod.mispodcast.ui.theme.AccentRed
import com.ferlagod.mispodcast.ui.viewmodel.PodcastViewModel

/** Episodio sobre el que se abre el menú de acciones (pulsación larga en una fila). */
data class EpisodeActionTarget(
    val episode: EpisodeEntity,
    val podcastTitle: String,
    val podcastArtworkUrl: String,
    val podcastFeedUrl: String = ""
)

/**
 * Detecta una pulsación larga sobre una fila sin interferir con sus botones, el deslizar o el
 * desplazamiento de la lista: observa los eventos antes que los hijos y, si el dedo se queda
 * quieto el tiempo de pulsación larga, vibra, llama a [onLongPress] y se queda con el resto del
 * gesto (así al soltar no se dispara el toque de la fila).
 */
fun Modifier.episodeLongPress(key: Any?, onLongPress: () -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // null si se agota el tiempo con el dedo quieto: pulsación larga
        val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var ended = false
            while (!ended) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                ended = change == null || !change.pressed || change.isConsumed ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            }
            true
        }
        if (endedEarly == null) {
            onLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

/** Versión composable de [episodeLongPress] que añade la vibración de pulsación larga. */
@Composable
fun Modifier.episodeActionsOnLongPress(key: Any?, onLongPress: () -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(onLongPress)
    return episodeLongPress(key) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        current()
    }
}

/**
 * Menú con todo lo que se puede hacer con un episodio, el mismo en todas las listas: reproducir a
 * continuación, cola, descarga, escuchado, favorito, compartir, ir al podcast y ver la ficha.
 *
 * @param onGoToPodcast null para ocultar la opción (p. ej. dentro de la ficha del propio podcast).
 * @param onShowDetails null si la pantalla no tiene ficha del episodio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeActionsSheet(
    target: EpisodeActionTarget,
    podcastViewModel: PodcastViewModel,
    onDismiss: () -> Unit,
    onGoToPodcast: (() -> Unit)? = null,
    onShowDetails: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val episode = target.episode
    val queuedIds by podcastViewModel.queuedEpisodeIds.collectAsState()
    val downloadStates by podcastViewModel.downloadStates.collectAsState()
    val inQueue = episode.id in queuedIds
    val downloadStatus = (downloadStates[episode.id] ?: podcastViewModel.getEpisodeDownloadState(episode)).status
    val downloadActions = LocalDownloadActions.current

    var showSheet by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun act(action: () -> Unit) {
        action()
        onDismiss()
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val artwork = episode.imageUrl.ifBlank { target.podcastArtworkUrl }
                    if (artwork.isNotBlank()) {
                        AsyncImage(
                            model = artwork,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        PodcastArtworkPlaceholder(
                            title = target.podcastTitle,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = episode.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = target.podcastTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))

                ActionRow(Icons.AutoMirrored.Filled.PlaylistPlay, stringResource(R.string.play_next)) {
                    act { podcastViewModel.swipePlayNext(episode.id) }
                }
                if (inQueue) {
                    ActionRow(Icons.Filled.RemoveCircleOutline, stringResource(R.string.remove_from_queue)) {
                        act { podcastViewModel.swipeRemoveFromQueue(episode.id) }
                    }
                } else {
                    ActionRow(Icons.AutoMirrored.Filled.PlaylistAdd, stringResource(R.string.add_to_queue_end)) {
                        act { podcastViewModel.swipeAddToQueue(episode.id) }
                    }
                }
                when (downloadStatus) {
                    DownloadStatus.DOWNLOADED -> ActionRow(Icons.Filled.Delete, stringResource(R.string.delete_download)) {
                        if (downloadActions == null || downloadActions.canDelete(episode.id)) {
                            showSheet = false
                            confirmDelete = true
                        } else {
                            act { downloadActions.onDeleteBlocked() }
                        }
                    }
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED ->
                        ActionRow(Icons.Filled.Close, stringResource(R.string.cancel_download)) {
                            act { podcastViewModel.cancelDownload(episode.id) }
                        }
                    DownloadStatus.NOT_DOWNLOADED -> ActionRow(Icons.Filled.Download, stringResource(R.string.download)) {
                        act { podcastViewModel.downloadEpisode(episode) }
                    }
                }
                ActionRow(
                    if (episode.isPlayed) Icons.Filled.Replay else Icons.Filled.CheckCircle,
                    stringResource(if (episode.isPlayed) R.string.mark_as_unplayed else R.string.mark_as_played)
                ) {
                    act { podcastViewModel.swipeTogglePlayed(episode.id, episode.isPlayed) }
                }
                ActionRow(
                    if (episode.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    stringResource(if (episode.isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite),
                    tint = if (episode.isFavorite) AccentRed else null
                ) {
                    act { podcastViewModel.toggleFavorite(episode.id, episode.isFavorite) }
                }
                ActionRow(Icons.Filled.Share, stringResource(R.string.action_share)) {
                    act { podcastViewModel.shareEpisode(context, episode, target.podcastTitle) }
                }
                if (onGoToPodcast != null) {
                    ActionRow(Icons.Filled.Podcasts, stringResource(R.string.action_go_to_podcast)) {
                        act(onGoToPodcast)
                    }
                }
                if (onShowDetails != null) {
                    ActionRow(Icons.Filled.Info, stringResource(R.string.action_episode_details)) {
                        act(onShowDetails)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.delete_download_title)) },
            text = { Text(stringResource(R.string.delete_download_message)) },
            confirmButton = {
                TextButton(onClick = {
                    act {
                        downloadActions?.delete?.invoke(episode.id) ?: podcastViewModel.deleteDownload(episode.id)
                    }
                }) { Text(stringResource(R.string.delete_download)) }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

fun com.ferlagod.mispodcast.data.local.model.EpisodeWithPodcast.toActionTarget() =
    EpisodeActionTarget(episode, podcastTitle, podcastArtworkUrl, podcastFeedUrl)
