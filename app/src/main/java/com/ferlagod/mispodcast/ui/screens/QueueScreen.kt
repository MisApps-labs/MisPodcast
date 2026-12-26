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

package com.ferlagod.mispodcast.ui.screens

import com.ferlagod.mispodcast.ui.components.EpisodeGesturesHint
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.ferlagod.mispodcast.ui.components.EpisodeActionTarget
import com.ferlagod.mispodcast.ui.components.EpisodeActionsSheet
import com.ferlagod.mispodcast.ui.components.episodeActionsOnLongPress
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.ferlagod.mispodcast.util.ShareHelper
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import com.ferlagod.mispodcast.ui.components.rememberReorderableLazyListState
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBoxValue
import com.ferlagod.mispodcast.ui.components.DeliberateSwipeBox
import com.ferlagod.mispodcast.ui.components.SwipeActionBackground
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.data.download.DownloadStatus
import com.ferlagod.mispodcast.data.local.model.QueueEpisodeItem
import com.ferlagod.mispodcast.data.local.model.QueueSortOption
import com.ferlagod.mispodcast.ui.theme.AccentRed
import com.ferlagod.mispodcast.ui.theme.IndigoSecondary
import com.ferlagod.mispodcast.ui.theme.RoyalBlueLight
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.ferlagod.mispodcast.ui.components.EmptyStateView
import com.ferlagod.mispodcast.ui.components.EpisodeDetailSheet
import com.ferlagod.mispodcast.ui.components.EpisodeDownloadButton
import com.ferlagod.mispodcast.ui.components.PodcastArtworkPlaceholder
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.ferlagod.mispodcast.ui.viewmodel.PlayerViewModel
import com.ferlagod.mispodcast.ui.viewmodel.PodcastViewModel
import com.ferlagod.mispodcast.ui.theme.AccentGreen

/**
 * Pantalla de administración de la cola de reproducción.
 *
 * Permite:
 * - Visualizar la lista de episodios pendientes y el capítulo en escucha activa.
 * - Reordenar elementos mediante arrastre táctil.
 * - Eliminar episodios mediante gesto de deslizamiento (Swipe-to-Dismiss).
 * - Ordenar automáticamente la cola según duración, tamaño, fecha o título.
 * - Vaciar la cola completa conservando el episodio en reproducción.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueueScreen(
    podcastViewModel: PodcastViewModel,
    playerViewModel: PlayerViewModel,
    onNavigateToNewReleases: () -> Unit = {},
    onPodcastClick: (podcastId: String, feedUrl: String) -> Unit = { _, _ -> }
) {
    val queueItems by podcastViewModel.queue.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    val currentPosMs by playerViewModel.currentPositionMs.collectAsState()
    val currentEpisode by playerViewModel.currentEpisode.collectAsState()
    val downloadStates by podcastViewModel.downloadStates.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current

    val undownloadedCount = remember(queueItems, downloadStates) {
        queueItems.count { item ->
            val st = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)
            st.status != DownloadStatus.DOWNLOADED && !item.episode.isDownloaded
        }
    }

    var showSortMenu by remember { mutableStateOf(false) }

    val totalDurationMs = remember(queueItems) {
        queueItems.sumOf { it.episode.duration }
    }
    val totalHours = totalDurationMs / 3600000
    val totalMins = (totalDurationMs % 3600000) / 60000

    var selectedEpisodeId by remember { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<EpisodeActionTarget?>(null) }
    val moveTopLabel = stringResource(R.string.move_to_top)
    val moveUpLabel = stringResource(R.string.move_up)
    val moveDownLabel = stringResource(R.string.move_down)
    val moveBottomLabel = stringResource(R.string.move_to_bottom)
    val removeLabel = stringResource(R.string.remove_from_queue)
    actionTarget?.let { target ->
        EpisodeActionsSheet(
            target = target,
            podcastViewModel = podcastViewModel,
            onDismiss = { actionTarget = null },
            onGoToPodcast = { onPodcastClick(target.episode.podcastId, target.podcastFeedUrl) },
            onShowDetails = { selectedEpisodeId = target.episode.id }
        )
    }
    val selectedEpisodeItem = remember(selectedEpisodeId, queueItems) {
        queueItems.find { it.episode.id == selectedEpisodeId }
    }

    // --- Reordenación por arrastre continuo ---
    // Los episodios que siguen al actual (misma regla que la lista de abajo)
    val baseSubsequentItems = remember(queueItems, currentEpisode?.id) {
        val activeId = currentEpisode?.id
        if (activeId != null) queueItems.filter { it.episode.id != activeId } else queueItems.drop(1)
    }
    val baseSubsequentIds = remember(baseSubsequentItems) { baseSubsequentItems.map { it.episode.id } }
    // Orden local mientras se arrastra (y justo después, hasta que la base de datos lo confirme)
    var localOrder by remember { mutableStateOf<List<String>?>(null) }
    val displayedSubsequentItems = remember(baseSubsequentItems, localOrder) {
        val order = localOrder ?: return@remember baseSubsequentItems
        val byId = baseSubsequentItems.associateBy { it.episode.id }
        order.mapNotNull { byId[it] } + baseSubsequentItems.filter { it.episode.id !in order }
    }
    val displayedIds = remember(displayedSubsequentItems) { displayedSubsequentItems.map { it.episode.id }.toSet() }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(
        listState = listState,
        canMove = { key -> key in displayedIds },
        onMove = { from, to ->
            val order = (localOrder ?: baseSubsequentIds).toMutableList()
            val fromIdx = order.indexOf(from)
            val toIdx = order.indexOf(to)
            if (fromIdx >= 0 && toIdx >= 0) {
                order.add(toIdx, order.removeAt(fromIdx))
                localOrder = order
            }
        },
        onSwap = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    )
    val isReordering = reorderState.isDragging

    // Al soltar se guarda una sola vez el movimiento completo (antes se escribía en cada paso)
    val finishReorder by rememberUpdatedState<(String) -> Unit> { key ->
        if (reorderState.draggingKey == key) {
            reorderState.onDragEnd()
            haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
            val order = localOrder
            val from = baseSubsequentIds.indexOf(key)
            val to = order?.indexOf(key) ?: -1
            if (from >= 0 && to >= 0 && from != to) {
                podcastViewModel.moveSubsequentQueueItem(from, to, currentEpisode?.id)
            } else {
                localOrder = null
            }
        }
    }
    val startReorder by rememberUpdatedState<(String) -> Unit> { key ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        reorderState.onDragStart(key)
    }

    // Descarta el orden local cuando la cola guardada ya lo refleja (o si no llega a reflejarlo)
    LaunchedEffect(baseSubsequentIds, isReordering, localOrder) {
        val order = localOrder ?: return@LaunchedEffect
        if (isReordering) return@LaunchedEffect
        if (order == baseSubsequentIds) {
            localOrder = null
        } else {
            delay(1500)
            localOrder = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
        // Encabezado principal y acciones
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.up_next),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.queue_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    // Lejos de «Ordenar»: juntos era fácil vaciar la cola por error
                    if (queueItems.isNotEmpty()) {
                        IconButton(
                            // Sin confirmación: el aviso que aparece permite deshacerlo
                            onClick = { podcastViewModel.clearQueue() }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = stringResource(R.string.clear_queue),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Resumen en texto: antes eran «chips» que parecían botones pero no hacían nada
                if (queueItems.isNotEmpty()) {
                    val durationText = if (totalDurationMs > 0) {
                        " · " + stringResource(
                            R.string.queue_total_duration_approx,
                            "${if (totalHours > 0) "${totalHours}h " else ""}${totalMins}m"
                        ).replaceFirstChar { it.lowercase() }
                    } else ""
                    Text(
                        text = pluralStringResource(R.plurals.queue_episode_count, queueItems.size, queueItems.size) + durationText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                // Acciones: en píldoras que pasan a otra línea si no caben (antes se partían a media palabra)
                if (queueItems.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        if (undownloadedCount > 0) {
                            AssistChip(
                                onClick = {
                                    queueItems.forEach { item ->
                                        val st = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)
                                        if (st.status != DownloadStatus.DOWNLOADED && !item.episode.isDownloaded) {
                                            podcastViewModel.downloadEpisode(item.episode)
                                        }
                                    }
                                    Toast.makeText(context, resources.getString(R.string.toast_downloading_n, undownloadedCount), Toast.LENGTH_SHORT).show()
                                },
                                label = { Text(stringResource(R.string.download_all_count, undownloadedCount)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                        }

                        if (queueItems.size > 2) {
                            Box {
                                AssistChip(
                                    onClick = { showSortMenu = true },
                                    label = { Text(stringResource(R.string.sort_short)) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                )
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    Text(
                                        text = stringResource(R.string.sort_rest_of_queue),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                    QueueSortOption.entries.forEach { sortOption ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(sortOption.titleRes),
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            },
                                            onClick = {
                                                showSortMenu = false
                                                podcastViewModel.sortQueue(sortOption, currentEpisode?.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val isCurrentPlayingInQueue = currentEpisode != null && queueItems.any { it.episode.id == currentEpisode?.id }

        val activeQueueEpisode = when {
            isCurrentPlayingInQueue -> {
                queueItems.firstOrNull { it.episode.id == currentEpisode?.id } ?: queueItems.first()
            }
            currentEpisode != null -> {
                currentEpisode?.let { ep ->
                    QueueEpisodeItem(
                        queueId = 0L,
                        positionIndex = 0,
                        isCurrentlyPlaying = true,
                        addedAt = System.currentTimeMillis(),
                        podcastTitle = playerViewModel.podcastTitle.value,
                        podcastArtworkUrl = playerViewModel.podcastArtworkUrl.value,
                        episode = ep
                    )
                }
            }
            else -> queueItems.firstOrNull()
        }

        if (activeQueueEpisode == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp, bottom = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Filled.Headphones,
                        title = stringResource(R.string.empty_queue_title),
                        subtitle = stringResource(R.string.empty_queue_subtitle_swipe),
                        actionLabel = stringResource(R.string.action_see_new_releases),
                        onAction = onNavigateToNewReleases
                    )
                }
            }
        } else {
            // 1. REGLA INAMOVIBLE: El episodio actual (posición 0) SIEMPRE permanece fijo arriba
            val firstItem = activeQueueEpisode
            val isCurrentItemActive = currentEpisode?.id == firstItem.episode.id
            val isAudioPlayingNow = isPlaying && isCurrentItemActive

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedEpisodeId = firstItem.episode.id },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        // Tarjeta compacta: el estado («sonando») lo dicen la onda y el botón, sin cabecera aparte
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val art = firstItem.episode.imageUrl.ifBlank { firstItem.podcastArtworkUrl }
                                if (art.isNotBlank()) {
                                    AsyncImage(
                                        model = art,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.medium),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    PodcastArtworkPlaceholder(
                                        title = firstItem.podcastTitle.ifBlank { firstItem.episode.title },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.medium),
                                        iconSize = 28.dp
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AudioWaveIndicator(
                                            isPlaying = isAudioPlayingNow,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (isAudioPlayingNow) stringResource(R.string.state_playing) else stringResource(R.string.state_paused),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = firstItem.episode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val activeDownloadState = downloadStates[firstItem.episode.id] ?: podcastViewModel.getEpisodeDownloadState(firstItem.episode)
                                EpisodeDownloadButton(
                                    downloadState = activeDownloadState,
                                    episodeId = firstItem.episode.id,
                                    onDownloadClick = {
                                        podcastViewModel.downloadEpisode(firstItem.episode)
                                        Toast.makeText(context, resources.getString(R.string.toast_downloading_episode), Toast.LENGTH_SHORT).show()
                                    }
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isCurrentItemActive) {
                                            playerViewModel.togglePlayPause()
                                        } else {
                                            playerViewModel.playEpisode(firstItem.episode, firstItem.podcastTitle, firstItem.podcastArtworkUrl)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = if (isAudioPlayingNow) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isAudioPlayingNow) stringResource(R.string.action_pause) else stringResource(R.string.action_play),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val progress = if (firstItem.episode.duration > 0) {
                                val current = if (isCurrentItemActive) currentPosMs else firstItem.episode.currentPositionMs
                                (current.toFloat() / firstItem.episode.duration.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val currentFormatted = formatQueueDuration(if (isCurrentItemActive) currentPosMs else firstItem.episode.currentPositionMs)
                                val remaining = if (firstItem.episode.duration > 0) (firstItem.episode.duration - (if (isCurrentItemActive) currentPosMs else firstItem.episode.currentPositionMs)).coerceAtLeast(0) else 0L
                                Text(
                                    text = currentFormatted,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "-${formatQueueDuration(remaining)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 2, 3 y 4. Elementos siguientes en la cola con Reordenación y Gestos Swipe
            val subsequentItems = displayedSubsequentItems
            if (subsequentItems.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.queue_up_next),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${subsequentItems.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "hint_episode_swipe") {
                    EpisodeGesturesHint(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                }

                itemsIndexed(
                    items = subsequentItems,
                    key = { _, item -> item.episode.id }
                ) { index, item ->
                    val episodeKey = item.episode.id
                    val isDragged = reorderState.draggingKey == episodeKey
                    val dragElevation by animateDpAsState(
                        targetValue = if (isDragged) 10.dp else 0.dp,
                        label = "queue_drag_elevation"
                    )
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragged) 1.03f else 1f,
                        label = "queue_drag_scale"
                    )
                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationY = reorderState.offsetOf(episodeKey)
                                scaleX = dragScale
                                scaleY = dragScale
                            }
                            // La fila arrastrada va pegada al dedo; las demás se apartan con un resorte suave
                            .animateItem(
                                placementSpec = if (isDragged) null else spring(
                                    stiffness = Spring.StiffnessMediumLow,
                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                )
                            )
                    ) {
                        // 4. Deslizar con resorte: solo actúa si se suelta pasado el umbral
                        DeliberateSwipeBox(
                            // Mismos gestos que en el resto de listas: derecha = cola, izquierda = escuchado
                            onSwipeStartToEnd = {
                                podcastViewModel.swipeRemoveFromQueue(item.episode.id)
                            },
                            onSwipeEndToStart = {
                                podcastViewModel.swipeMarkPlayedAndRemoveFromQueue(item.episode.id)
                            },
                            dismissOnAction = true,
                            backgroundContent = { direction, armed, _ ->
                                val isStartToEnd = direction == SwipeToDismissBoxValue.StartToEnd
                                val isEndToStart = direction == SwipeToDismissBoxValue.EndToStart

                                val backgroundColor = when {
                                    isStartToEnd -> AccentRed
                                    isEndToStart -> AccentGreen
                                    else -> Color.Transparent
                                }

                                val alignment = when {
                                    isStartToEnd -> Alignment.CenterStart
                                    isEndToStart -> Alignment.CenterEnd
                                    else -> Alignment.Center
                                }

                                SwipeActionBackground(
                                    color = backgroundColor,
                                    armed = armed,
                                    alignment = alignment,
                                    verticalPadding = 5.dp
                                ) {
                                    if (isStartToEnd) {
                                        Icon(
                                            imageVector = Icons.Filled.RemoveCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.remove_from_queue),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    } else if (isEndToStart) {
                                        Text(
                                            text = stringResource(R.string.mark_played_short),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 5.dp)
                                    // Mantener pulsada la tarjeta abre las acciones, como en el resto de
                                    // listas; para reordenar se arrastra el asa
                                    .episodeActionsOnLongPress(episodeKey) {
                                        actionTarget = EpisodeActionTarget(item.episode, item.podcastTitle, item.podcastArtworkUrl)
                                    }
                                    // Pulsar la fila la reproduce; la ficha está en el menú de pulsación larga
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        playerViewModel.playEpisode(item.episode, item.podcastTitle, item.podcastArtworkUrl)
                                    }
                                    // Lector de pantalla: mover y quitar sin arrastrar (antes estaban en un menú ⋮)
                                    .semantics {
                                        val lastIndex = subsequentItems.lastIndex
                                        customActions = listOfNotNull(
                                            if (index > 0) CustomAccessibilityAction(moveTopLabel) {
                                                podcastViewModel.moveSubsequentQueueItem(index, 0, currentEpisode?.id); true
                                            } else null,
                                            if (index > 0) CustomAccessibilityAction(moveUpLabel) {
                                                podcastViewModel.moveSubsequentQueueItem(index, index - 1, currentEpisode?.id); true
                                            } else null,
                                            if (index < lastIndex) CustomAccessibilityAction(moveDownLabel) {
                                                podcastViewModel.moveSubsequentQueueItem(index, index + 1, currentEpisode?.id); true
                                            } else null,
                                            if (index < lastIndex) CustomAccessibilityAction(moveBottomLabel) {
                                                podcastViewModel.moveSubsequentQueueItem(index, lastIndex, currentEpisode?.id); true
                                            } else null,
                                            CustomAccessibilityAction(removeLabel) {
                                                podcastViewModel.swipeRemoveFromQueue(item.episode.id); true
                                            }
                                        )
                                    },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDragged) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = dragElevation)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 0.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Portada del episodio/podcast con bordes redondeados (8dp)
                                    val episodeCoverUrl = item.episode.imageUrl.ifBlank { item.podcastArtworkUrl }
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (episodeCoverUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = episodeCoverUrl,
                                                contentDescription = item.episode.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            PodcastArtworkPlaceholder(
                                                title = item.podcastTitle.ifBlank { item.episode.title },
                                                modifier = Modifier.fillMaxSize(),
                                                iconSize = 24.dp
                                            )
                                        }

                                        // Índice de posición en la cola superpuesto con elegancia
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .background(
                                                    color = Color.Black.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(topEnd = 6.dp, bottomStart = 8.dp)
                                                )
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "${index + 2}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.episode.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        // El podcast se recorta antes que la duración, que siempre se lee
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.podcastTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            val durationMin = item.episode.duration / 60000
                                            if (durationMin > 0) {
                                                Text(
                                                    text = " · ${durationMin} min",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        if (item.episode.duration > 0 && item.episode.currentPositionMs > 0) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = {
                                                    (item.episode.currentPositionMs.toFloat() / item.episode.duration.toFloat()).coerceIn(0f, 1f)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth(0.6f)
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(2.dp)),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                drawStopIndicator = {}
                                            )
                                        }
                                    }

                                    val itemDownloadState = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)
                                    EpisodeDownloadButton(
                                        downloadState = itemDownloadState,
                                        episodeId = item.episode.id,
                                        onDownloadClick = {
                                            podcastViewModel.downloadEpisode(item.episode)
                                            Toast.makeText(context, resources.getString(R.string.toast_downloading_episode), Toast.LENGTH_SHORT).show()
                                        }
                                    )

                                    // 3. Asa de arrastre: la fila sigue al dedo en tiempo real. La clave es el id
                                    // (no el índice) para que el gesto no se corte al cambiar de posición.
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 48.dp)
                                            .pointerInput(episodeKey) {
                                                detectDragGestures(
                                                    onDragStart = { startReorder(episodeKey) },
                                                    onDragEnd = { finishReorder(episodeKey) },
                                                    onDragCancel = { finishReorder(episodeKey) },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        reorderState.onDrag(dragAmount.y)
                                                    }
                                                )
                                            }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DragHandle,
                                            contentDescription = stringResource(R.string.drag_handle_description),
                                            tint = if (isDragged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Ficha completa del episodio (ModalBottomSheet) al pulsar sobre cualquier episodio de la cola
    selectedEpisodeItem?.let { item ->
        val isItemPlaying = currentEpisode?.id == item.episode.id && isPlaying
        val epDownloadState = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)

        EpisodeDetailSheet(
            episode = item.episode,
            podcastTitle = item.podcastTitle,
            podcastArtwork = item.podcastArtworkUrl,
            isPlaying = isItemPlaying,
            downloadState = epDownloadState,
            onDismiss = { selectedEpisodeId = null },
            onSeekToPosition = { pos ->
                playerViewModel.playEpisodeFrom(item.episode, item.podcastTitle, item.podcastArtworkUrl, pos)
            },
            onPlayClick = {
                if (isItemPlaying) {
                    playerViewModel.togglePlayPause()
                } else {
                    playerViewModel.playEpisode(item.episode, item.podcastTitle, item.podcastArtworkUrl)
                }
            },
            onAddToQueue = {
                podcastViewModel.addEpisodeToQueue(item.episode.id)
                Toast.makeText(context, resources.getString(R.string.toast_added_to_queue), Toast.LENGTH_SHORT).show()
            },
            onToggleFavorite = {
                podcastViewModel.toggleFavorite(item.episode.id, item.episode.isFavorite)
            },
            onDownloadClick = {
                podcastViewModel.downloadEpisode(item.episode)
                Toast.makeText(context, resources.getString(R.string.toast_downloading_episode), Toast.LENGTH_SHORT).show()
            },
            onTogglePlayed = {
                podcastViewModel.toggleEpisodePlayed(item.episode.id, item.episode.isPlayed)
                val msg = if (!item.episode.isPlayed) resources.getString(R.string.toast_marked_as_played) else resources.getString(R.string.toast_marked_as_unplayed)
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
            onShareClick = {
                ShareHelper.shareEpisode(
                    context = context,
                    episodeTitle = item.episode.title,
                    podcastTitle = item.podcastTitle,
                    episodeLink = item.episode.link,
                    audioUrl = item.episode.audioUrl
                )
            }
        )
    }
}
}

@Composable
private fun AudioWaveIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Color.White
) {
    val infiniteTransition = rememberInfiniteTransition(label = "audio_wave")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(460, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b3"
    )
    val bar4 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(580, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b4"
    )

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.4f, 0.75f, 0.35f, 0.6f)
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14 * h).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}

private fun formatQueueDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(java.util.Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
