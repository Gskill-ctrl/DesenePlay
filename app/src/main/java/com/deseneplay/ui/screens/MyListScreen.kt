package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.EmptyMyListState
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.components.PhoneWideCard
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.MyListViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel

/**
 * My List — the saved titles and what is still in progress, on the site's page
 * rhythm: one intro head, a continue rail of 16:9 cards, then the poster wall
 * with its remove control.
 */
@Composable
fun MyListScreen(
    navController: NavHostController,
    viewModel: MyListViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val showImages by viewModel.showImages.collectAsStateWithLifecycle()
    val kidsMode by settingsViewModel.kidsMode.collectAsStateWithLifecycle()

    val isEmpty = favorites.isEmpty() && continueWatching.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PhonePageIntro(
            kicker = "Lista mea",
            title = "Ce păstrezi",
            subtitle = when {
                isEmpty -> "Adaugă desene favorite pentru a le găsi aici."
                favorites.isEmpty() -> "${continueWatching.size} în progres"
                favorites.size == 1 -> "1 titlu salvat · ${continueWatching.size} în progres"
                else -> "${favorites.size} titluri salvate · ${continueWatching.size} în progres"
            },
            modifier = Modifier.padding(
                start = PhoneMetrics.Gutter,
                end = PhoneMetrics.Gutter,
                top = 14.dp,
            ),
        )

        if (isEmpty) {
            EmptyMyListState { navController.navigate(Screen.Catalog.route) }
        } else {
            if (continueWatching.isNotEmpty()) {
                ContinueRail(
                    episodes = continueWatching,
                    showImages = showImages,
                    onOpen = { showId, season, number ->
                        navController.navigate(Screen.Watch(showId, season, number).route)
                    },
                    onRemove = viewModel::toggleFavorite,
                )
            }

            if (favorites.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhoneSectionHeading(
                        title = "Titluri salvate",
                        kicker = if (favorites.size == 1) "1 ÎN LISTĂ" else "${favorites.size} ÎN LISTĂ",
                        modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        favorites.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { show ->
                                    SavedPoster(
                                        show = show,
                                        kidsMode = kidsMode,
                                        onOpen = {
                                            navController.navigate(Screen.ShowDetail(show.slug).route)
                                        },
                                        onRemove = { viewModel.toggleFavorite(show.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The continue rail: 16:9 cards with the S/E mark and the remove heart. */
@Composable
private fun ContinueRail(
    episodes: List<Episode>,
    showImages: Map<String, String>,
    onOpen: (String, Int, Int) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhoneSectionHeading(
            title = "Continuă",
            kicker = "RĂMASE ÎN PAUZĂ",
            modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                episodes,
                key = { "${it.showId}-${it.season}-${it.number}" },
            ) { episode ->
                Box(modifier = Modifier.width(248.dp)) {
                    PhoneWideCard(
                        title = episode.name,
                        subtitle = "Sezonul ${episode.season} · Episodul ${episode.number}",
                        imagePath = showImages[episode.showId].orEmpty(),
                        tag = "S${episode.season} E${episode.number}",
                        onClick = { onOpen(episode.showId, episode.season, episode.number) },
                    )
                    IconButton(
                        onClick = { onRemove(episode.showId) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Ds.colors.background.copy(alpha = 0.72f)),
                    ) {
                        Icon(
                            imageVector = AppIcons.Heart,
                            contentDescription = "Scoate din listă",
                            tint = Ds.colors.pink,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** A saved poster with the remove control lifted onto its top-left corner. */
@Composable
private fun SavedPoster(
    show: Show,
    kidsMode: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        PhonePosterCard(
            show = show,
            onClick = onOpen,
            kidsMode = kidsMode,
            modifier = Modifier.fillMaxWidth(),
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(Ds.colors.background.copy(alpha = 0.72f)),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Scoate ${show.title} din listă",
                tint = Ds.colors.muted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
