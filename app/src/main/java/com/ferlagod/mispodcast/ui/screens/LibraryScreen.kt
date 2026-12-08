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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ferlagod.mispodcast.R
import com.ferlagod.mispodcast.ui.viewmodel.PlayerViewModel
import com.ferlagod.mispodcast.ui.viewmodel.PodcastViewModel

/** Secciones de la Biblioteca, en el orden de sus pestañas. */
enum class LibrarySection(val labelRes: Int) {
    SUBSCRIPTIONS(R.string.nav_subscriptions),
    DOWNLOADS(R.string.menu_downloads),
    FAVORITES(R.string.filter_favorites),
    HISTORY(R.string.menu_history)
}

/**
 * Pestaña Biblioteca: todo lo «tuyo» en un solo sitio (suscripciones, descargas, favoritos e
 * historial). Antes descargas, favoritos e historial estaban escondidos en el menú «Más».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    podcastViewModel: PodcastViewModel,
    playerViewModel: PlayerViewModel,
    onNavigateToAddPodcast: () -> Unit,
    onPodcastClick: (podcastId: String, feedUrl: String) -> Unit,
    initialSection: LibrarySection = LibrarySection.SUBSCRIPTIONS
) {
    var selected by rememberSaveable { mutableIntStateOf(initialSection.ordinal) }
    val section = LibrarySection.entries[selected]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nav_library),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            IconButton(
                onClick = onNavigateToAddPodcast,
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.menu_add_podcast),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selected,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.background,
            divider = {}
        ) {
            LibrarySection.entries.forEach { option ->
                Tab(
                    selected = selected == option.ordinal,
                    onClick = { selected = option.ordinal },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = {
                        Text(
                            text = stringResource(option.labelRes),
                            fontWeight = if (selected == option.ordinal) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (section) {
                LibrarySection.SUBSCRIPTIONS -> SubscriptionsScreen(
                    podcastViewModel = podcastViewModel,
                    onNavigateToAddPodcast = onNavigateToAddPodcast,
                    onPodcastClick = onPodcastClick,
                    embedded = true
                )
                LibrarySection.DOWNLOADS -> DownloadsScreen(
                    podcastViewModel = podcastViewModel,
                    playerViewModel = playerViewModel,
                    onPodcastClick = onPodcastClick,
                    embedded = true
                )
                LibrarySection.FAVORITES -> FavoritesScreen(
                    podcastViewModel = podcastViewModel,
                    playerViewModel = playerViewModel,
                    onPodcastClick = onPodcastClick,
                    embedded = true
                )
                LibrarySection.HISTORY -> HistoryScreen(
                    podcastViewModel = podcastViewModel,
                    playerViewModel = playerViewModel,
                    onPodcastClick = onPodcastClick,
                    embedded = true
                )
            }
        }
    }
}
