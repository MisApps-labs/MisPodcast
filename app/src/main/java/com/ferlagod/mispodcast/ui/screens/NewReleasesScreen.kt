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

import com.ferlagod.mispodcast.ui.components.EpisodeActionTarget
import com.ferlagod.mispodcast.ui.components.EpisodeActionsSheet
import com.ferlagod.mispodcast.ui.components.episodeActionsOnLongPress
import com.ferlagod.mispodcast.ui.components.toActionTarget
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.SwipeRight
import com.ferlagod.mispodcast.ui.components.HintIds
import com.ferlagod.mispodcast.ui.components.OneTimeHint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.data.download.EpisodeDownloadState
import com.ferlagod.mispodcast.data.local.model.EpisodeWithPodcast
import com.ferlagod.mispodcast.ui.components.EpisodeDownloadButton
import com.ferlagod.mispodcast.ui.theme.AccentRed
import com.ferlagod.mispodcast.ui.theme.IndigoSecondary
import com.ferlagod.mispodcast.ui.viewmodel.PlayerViewModel
import com.ferlagod.mispodcast.ui.viewmodel.PodcastViewModel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.ferlagod.mispodcast.ui.components.EqualizerIndicator
import com.ferlagod.mispodcast.ui.components.SwipeableEpisodeRow
import com.ferlagod.mispodcast.ui.components.EpisodeDetailSheet
import com.ferlagod.mispodcast.util.ShareHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.ferlagod.mispodcast.ui.components.PodcastArtworkPlaceholder

/**
 * Pantalla de novedades: muestra cronológicamente los nuevos episodios publicados
 * por los podcasts seguidos con posterioridad a la fecha de suscripción del usuario.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewReleasesScreen(
    podcastViewModel: PodcastViewModel,
    playerViewModel: PlayerViewModel,
    onNavigateToAddPodcast: () -> Unit = {},
    onPodcastClick: (podcastId: String, feedUrl: String) -> Unit = { _, _ -> },
    onNavigateToLibrary: () -> Unit = {}
) {
    val newReleases by podcastViewModel.newReleases.collectAsState()
    val subscribedPodcasts by podcastViewModel.subscribedPodcasts.collectAsState()
    val downloadStates by podcastViewModel.downloadStates.collectAsState()
    val isRefreshing by podcastViewModel.isRefreshing.collectAsState()
    val queue by podcastViewModel.queue.collectAsState()
    val currentPlayingEpisode by playerViewModel.currentEpisode.collectAsState()
    val isPlaying by playerViewModel.isPlaying.collectAsState()
    var episodeFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(EpisodeFilter.ALL) }
    val filteredReleases = remember(newReleases, downloadStates, episodeFilter) {
        if (episodeFilter == EpisodeFilter.ALL) newReleases
        else newReleases.filter { episodeFilter.matches(it.episode, downloadStates[it.episode.id]) }
    }
    val context = LocalContext.current

    // Ficha del episodio abierta al pulsar su título
    var selectedEpisodeId by remember { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<EpisodeActionTarget?>(null) }
    actionTarget?.let { target ->
        EpisodeActionsSheet(
            target = target,
            podcastViewModel = podcastViewModel,
            onDismiss = { actionTarget = null },
            onGoToPodcast = { onPodcastClick(target.episode.podcastId, target.podcastFeedUrl) },
            onShowDetails = { selectedEpisodeId = target.episode.id }
        )
    }
    val selectedItem = remember(selectedEpisodeId, newReleases) {
        newReleases.find { it.episode.id == selectedEpisodeId }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { podcastViewModel.refreshAllPodcasts() },
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
        // Cabecera: título solo en su fila y acciones debajo, que pasan de línea si no caben
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.from_your_subscriptions),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.nav_new_releases),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.new_releases_recent_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (newReleases.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 10.dp)
                    ) {
                        var showEnqueueMenu by remember { mutableStateOf(false) }
                        Box {
                            AssistChip(
                                onClick = { showEnqueueMenu = true },
                                label = { Text(stringResource(R.string.action_enqueue)) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            )
                            DropdownMenu(
                                expanded = showEnqueueMenu,
                                onDismissRequest = { showEnqueueMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.enqueue_all_next)) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                                    },
                                    onClick = {
                                        showEnqueueMenu = false
                                        podcastViewModel.enqueueAllNewReleases(toTop = true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.enqueue_all_last)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Queue, contentDescription = null)
                                    },
                                    onClick = {
                                        showEnqueueMenu = false
                                        podcastViewModel.enqueueAllNewReleases(toTop = false)
                                    }
                                )
                            }
                        }

                        AssistChip(
                            // Sin confirmación: el aviso que aparece permite deshacerlo
                            onClick = { podcastViewModel.clearAllNewReleases() },
                            label = { Text(stringResource(R.string.clear)) },
                            leadingIcon = {
                                Icon(Icons.Filled.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                }
            }
        }

        if (newReleases.isEmpty()) {
            item {
                // Con suscripciones, vacío significa «estás al día»: se ofrece comprobar de nuevo o ir
                // a tus podcasts. Sin suscripciones, el paso siguiente es descubrir alguno.
                val hasSubscriptions = subscribedPodcasts.isNotEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasSubscriptions) Icons.Filled.DoneAll else Icons.Filled.Podcasts,
                                contentDescription = null,
                                tint = if (hasSubscriptions) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(if (hasSubscriptions) R.string.new_releases_up_to_date else R.string.empty_new_releases),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (hasSubscriptions) R.string.new_releases_up_to_date_sub else R.string.empty_new_releases_subtitle
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        if (hasSubscriptions) {
                            Button(
                                onClick = { podcastViewModel.refreshAllPodcasts() },
                                enabled = !isRefreshing,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(stringResource(if (isRefreshing) R.string.new_releases_checking else R.string.new_releases_check_now))
                            }
                            TextButton(onClick = onNavigateToLibrary) {
                                Text(stringResource(R.string.new_releases_see_podcasts))
                            }
                        } else {
                            Button(
                                onClick = onNavigateToAddPodcast,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(stringResource(R.string.action_explore_podcasts))
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "new_releases_filters") {
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    items(EpisodeFilter.entries.size) { index ->
                        val filter = EpisodeFilter.entries[index]
                        androidx.compose.material3.FilterChip(
                            selected = episodeFilter == filter,
                            onClick = { episodeFilter = filter },
                            label = { Text(stringResource(filter.labelRes)) }
                        )
                    }
                }
            }
            if (filteredReleases.isEmpty()) {
                item(key = "new_releases_filter_empty") {
                    Text(
                        text = stringResource(R.string.no_episodes_match_filter, stringResource(episodeFilter.labelRes)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(40.dp)
                    )
                }
            }
            item(key = "hint_episode_swipe") {
                OneTimeHint(
                    hintId = HintIds.EPISODE_SWIPE,
                    text = stringResource(R.string.hint_episode_swipe),
                    icon = Icons.Filled.SwipeRight,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }
            items(filteredReleases, key = { it.episode.id }) { item ->
                val downloadState = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)
                val inQueue = remember(queue, item.episode.id) {
                    queue.any { it.episode.id == item.episode.id }
                }
                val isPlayingThis = isPlaying && currentPlayingEpisode?.id == item.episode.id

                SwipeableEpisodeRow(
                    modifier = Modifier.episodeActionsOnLongPress(item.episode.id) {
                        actionTarget = item.toActionTarget()
                    },
                    isPlayed = item.episode.isPlayed,
                    inQueue = inQueue,
                    onSwipeToQueue = {
                        podcastViewModel.swipeToggleQueue(item.episode.id, inQueue)
                    },
                    onSwipePlayNext = {
                        podcastViewModel.swipePlayNext(item.episode.id)
                    },
                    onSwipeToComplete = {
                        podcastViewModel.swipeTogglePlayed(item.episode.id, item.episode.isPlayed)
                    }
                ) {
                    NewReleaseCard(
                        item = item,
                        inQueue = inQueue,
                        isPlaying = isPlayingThis,
                        downloadState = downloadState,
                        onPlay = {
                            playerViewModel.playEpisode(item.episode, item.podcastTitle, item.podcastArtworkUrl)
                        },
                        onAddToQueue = {
                            podcastViewModel.addEpisodeToQueue(item.episode.id)
                        },
                        onAddToQueueTop = {
                            podcastViewModel.addEpisodeToQueueTop(item.episode.id)
                        },
                        onRemoveFromQueue = {
                            podcastViewModel.removeEpisodeFromQueue(item.episode.id)
                        },
                        onToggleFavorite = {
                            podcastViewModel.toggleFavorite(item.episode.id, item.episode.isFavorite)
                        },
                        onDownload = {
                            podcastViewModel.downloadEpisode(item.episode)
                        },
                        onMarkAsPlayed = {
                            podcastViewModel.markEpisodeAsPlayed(item.episode.id)
                        },
                        onEpisodeClick = { selectedEpisodeId = item.episode.id },
                        onPodcastClick = { onPodcastClick(item.episode.podcastId, item.podcastFeedUrl) }
                    )
                }
            }
        }
    }
}

    selectedItem?.let { item ->
        val isItemPlaying = isPlaying && currentPlayingEpisode?.id == item.episode.id
        val itemDownloadState = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode)
        EpisodeDetailSheet(
            episode = item.episode,
            podcastTitle = item.podcastTitle,
            podcastArtwork = item.podcastArtworkUrl,
            isPlaying = isItemPlaying,
            downloadState = itemDownloadState,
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
            onAddToQueue = { podcastViewModel.swipeAddToQueue(item.episode.id) },
            onToggleFavorite = { podcastViewModel.toggleFavorite(item.episode.id, item.episode.isFavorite) },
            onDownloadClick = { podcastViewModel.downloadEpisode(item.episode) },
            onTogglePlayed = { podcastViewModel.swipeTogglePlayed(item.episode.id, item.episode.isPlayed) },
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

@Composable
private fun NewReleaseCard(
    item: EpisodeWithPodcast,
    inQueue: Boolean,
    isPlaying: Boolean = false,
    downloadState: EpisodeDownloadState,
    onPlay: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToQueueTop: () -> Unit,
    onRemoveFromQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onMarkAsPlayed: () -> Unit,
    onEpisodeClick: () -> Unit,
    onPodcastClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val dateText = remember(item.episode.pubDate) {
        val now = System.currentTimeMillis()
        val diffDays = (now - item.episode.pubDate) / (1000 * 60 * 60 * 24)
        when {
            diffDays == 0L -> resources.getString(R.string.date_today)
            diffDays == 1L -> resources.getString(R.string.date_yesterday)
            diffDays < 7L -> resources.getString(R.string.date_days_ago, diffDays.toInt())
            else -> java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(item.episode.pubDate))
        }
    }

    Card(
        onClick = onEpisodeClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val art = item.episode.imageUrl.ifBlank { item.podcastArtworkUrl }
                if (art.isNotBlank()) {
                    AsyncImage(
                        model = art,
                        contentDescription = null,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    PodcastArtworkPlaceholder(
                        title = item.podcastTitle,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.podcastTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onPodcastClick)
                        )
                        if (isPlaying) {
                            EqualizerIndicator(
                                isPlaying = true,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(width = 16.dp, height = 12.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$dateText · ${item.episode.duration / 60000} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (inQueue) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = stringResource(R.string.in_queue),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Botón rápido para marcar episodio individual como reproducido
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMarkAsPlayed()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.mark_as_played),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFavorite()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (item.episode.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(if (item.episode.isFavorite) R.string.action_remove_favorite else R.string.action_add_favorite),
                            tint = if (item.episode.isFavorite) AccentRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = item.episode.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (item.episode.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                // Limpiar posibles etiquetas HTML del texto
                val cleanDesc = remember(item.episode.description) {
                    com.ferlagod.mispodcast.util.HtmlText.toPlainText(item.episode.description)
                }
                Text(
                    text = cleanDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botones de acción directa: Reproducir, Siguiente (Up Next), + Cola, Descargar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlay()
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.play_episode), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                if (!inQueue) {
                    // Solo icono: con texto, los cuatro botones no caben en un móvil y «Reproducir»
                    // quedaba cortado. La etiqueta se ve al mantener pulsado y la lee TalkBack.
                    LabeledIconAction(label = stringResource(R.string.play_next)) {
                        FilledTonalIconButton(
                            onClick = onAddToQueueTop,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = stringResource(R.string.play_next),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    LabeledIconAction(label = stringResource(R.string.play_last)) {
                        OutlinedIconButton(
                            onClick = onAddToQueue,
                            colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                Icons.Filled.Queue,
                                contentDescription = stringResource(R.string.play_last),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onRemoveFromQueue,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(stringResource(R.string.in_queue), maxLines = 1, softWrap = false)
                    }
                }

                EpisodeDownloadButton(
                    downloadState = downloadState,
                    onDownloadClick = onDownload,
                    episodeId = item.episode.id
                )
            }
        }
    }
}

/** Botón de solo icono que muestra su [label] en un tooltip al mantenerlo pulsado. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LabeledIconAction(label: String, content: @Composable () -> Unit) {
    androidx.compose.material3.TooltipBox(
        positionProvider = androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider(
            androidx.compose.material3.TooltipAnchorPosition.Above
        ),
        tooltip = { PlainTooltip { Text(label) } },
        state = androidx.compose.material3.rememberTooltipState()
    ) {
        content()
    }
}
