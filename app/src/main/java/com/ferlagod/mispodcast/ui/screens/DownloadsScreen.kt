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

import android.text.format.Formatter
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.data.download.DownloadStatus
import com.ferlagod.mispodcast.data.download.EpisodeDownloadState
import com.ferlagod.mispodcast.data.local.model.EpisodeWithPodcast
import com.ferlagod.mispodcast.ui.components.EpisodeActionTarget
import com.ferlagod.mispodcast.ui.components.EpisodeActionsSheet
import com.ferlagod.mispodcast.ui.components.EpisodeDownloadButton
import com.ferlagod.mispodcast.ui.components.LocalDownloadActions
import com.ferlagod.mispodcast.ui.components.PodcastArtworkPlaceholder
import com.ferlagod.mispodcast.ui.components.episodeActionsOnLongPress
import com.ferlagod.mispodcast.ui.components.toActionTarget
import com.ferlagod.mispodcast.ui.viewmodel.PlayerViewModel
import com.ferlagod.mispodcast.ui.viewmodel.PodcastViewModel

/** Filtros de la pantalla Descargas: lo que más se usa para liberar espacio. */
private enum class DownloadsFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    UNPLAYED(R.string.filter_unplayed),
    PLAYED(R.string.filter_played);

    fun matches(item: EpisodeWithPodcast): Boolean = when (this) {
        ALL -> true
        UNPLAYED -> !item.episode.isPlayed
        PLAYED -> item.episode.isPlayed
    }
}

/**
 * Todo lo descargado en un sitio: cuánto ocupa, qué se está descargando y borrado por lotes
 * (por ejemplo, todo lo ya escuchado) para liberar espacio.
 *
 * @param embedded true dentro de Biblioteca, sin barra superior propia.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    podcastViewModel: PodcastViewModel,
    playerViewModel: PlayerViewModel,
    onNavigateBack: () -> Unit = {},
    onPodcastClick: (podcastId: String, feedUrl: String) -> Unit = { _, _ -> },
    embedded: Boolean = false
) {
    val downloaded by podcastViewModel.downloadedEpisodes.collectAsState()
    val totalBytes by podcastViewModel.downloadedBytes.collectAsState()
    val active by podcastViewModel.activeDownloads.collectAsState()
    val downloadStates by podcastViewModel.downloadStates.collectAsState()
    val currentEpisode by playerViewModel.currentEpisode.collectAsState()
    val downloadActions = LocalDownloadActions.current
    val context = LocalContext.current

    var filter by rememberSaveable { mutableStateOf(DownloadsFilter.ALL) }
    val shown = remember(downloaded, filter) { downloaded.filter { filter.matches(it) } }
    // El episodio cargado en el reproductor no se puede borrar (ExoPlayer lee su archivo)
    val deletable = remember(shown, currentEpisode?.id) {
        shown.filter { downloadActions?.canDelete?.invoke(it.episode.id) ?: (it.episode.id != currentEpisode?.id) }
    }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<EpisodeActionTarget?>(null) }

    actionTarget?.let { target ->
        EpisodeActionsSheet(
            target = target,
            podcastViewModel = podcastViewModel,
            onDismiss = { actionTarget = null },
            onGoToPodcast = { onPodcastClick(target.episode.podcastId, target.podcastFeedUrl) }
        )
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text(pluralStringResource(R.plurals.downloads_delete_confirm_title, deletable.size, deletable.size)) },
            text = { Text(stringResource(R.string.delete_download_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmBatchDelete = false
                    podcastViewModel.deleteDownloads(deletable.map { it.episode.id })
                }) { Text(stringResource(R.string.delete_download)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    val content: @Composable (PaddingValues) -> Unit = { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (embedded) 4.dp else 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 12.dp
            )
        ) {
            if (downloaded.isNotEmpty()) item(key = "summary") {
                Text(
                    text = pluralStringResource(
                        R.plurals.downloads_summary,
                        downloaded.size,
                        downloaded.size,
                        Formatter.formatShortFileSize(context, totalBytes)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (active.isNotEmpty()) {
                item(key = "active_header") {
                    SectionLabel(stringResource(R.string.downloads_in_progress))
                }
                items(active, key = { "active_" + it.first.episode.id }) { (item, state) ->
                    ActiveDownloadRow(
                        item = item,
                        state = state,
                        onCancel = { podcastViewModel.cancelDownload(item.episode.id) }
                    )
                }
                item(key = "active_spacer") { Spacer(Modifier.height(12.dp)) }
            }

            if (downloaded.isNotEmpty()) {
                item(key = "filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DownloadsFilter.entries.toList(), key = { it.name }) { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(stringResource(option.labelRes)) }
                            )
                        }
                    }
                }
                if (deletable.isNotEmpty()) {
                    item(key = "batch_delete") {
                        TextButton(onClick = { confirmBatchDelete = true }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(pluralStringResource(R.plurals.downloads_delete_shown, deletable.size, deletable.size))
                        }
                    }
                }
            }

            items(shown, key = { it.episode.id }) { item ->
                DownloadedEpisodeRow(
                    item = item,
                    downloadState = downloadStates[item.episode.id] ?: podcastViewModel.getEpisodeDownloadState(item.episode),
                    onPlay = { playerViewModel.playEpisode(item.episode, item.podcastTitle, item.podcastArtworkUrl) },
                    onDownloadClick = { podcastViewModel.downloadEpisode(item.episode) },
                    modifier = Modifier.episodeActionsOnLongPress(item.episode.id) {
                        actionTarget = item.toActionTarget()
                    }
                )
            }

            if (downloaded.isEmpty() && active.isEmpty()) {
                item(key = "empty") { DownloadsEmptyState() }
            }
        }
    }

    if (embedded) {
        content(PaddingValues(bottom = 128.dp))
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.menu_downloads),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.btn_back))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            content = content
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}

@Composable
private fun EpisodeArtwork(item: EpisodeWithPodcast) {
    val artwork = item.episode.imageUrl.ifBlank { item.podcastArtworkUrl }
    if (artwork.isNotBlank()) {
        AsyncImage(
            model = artwork,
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
}

@Composable
private fun ActiveDownloadRow(
    item: EpisodeWithPodcast,
    state: EpisodeDownloadState,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodeArtwork(item)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.episode.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            if (state.status == DownloadStatus.QUEUED || state.progress <= 0f) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            }
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel_download))
        }
    }
}

@Composable
private fun DownloadedEpisodeRow(
    item: EpisodeWithPodcast,
    downloadState: EpisodeDownloadState,
    onPlay: () -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EpisodeArtwork(item)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (item.episode.isPlayed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                val size = item.episode.fileSizeBytes.takeIf { it > 0L }?.let { Formatter.formatShortFileSize(context, it) }
                val played = if (item.episode.isPlayed) stringResource(R.string.filter_played) else null
                Text(
                    text = listOfNotNull(item.podcastTitle, size, played).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onPlay) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.action_play),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            EpisodeDownloadButton(
                downloadState = downloadState,
                episodeId = item.episode.id,
                onDownloadClick = onDownloadClick
            )
        }
    }
}

@Composable
private fun DownloadsEmptyState() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp, start = 24.dp, end = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.DownloadDone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.downloads_empty),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.downloads_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
