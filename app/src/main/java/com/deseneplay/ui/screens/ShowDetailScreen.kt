package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.DesenePlayTopBar
import com.deseneplay.ui.components.PhoneArtwork
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneCtaVariant
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetaPill
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.debug.recomp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.components.DsLoader
import com.deseneplay.ui.design.components.DsProgressTrack
import com.deseneplay.ui.design.components.DsTextToggle
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.ShowDetailViewModel

private const val DESCRIPTION_COLLAPSE_LIMIT = 200
private const val RELATED_SHOWS_LIMIT = 6

/**
 * Show detail — the site's title page: poster billboard with the channel
 * kicker, the Bebas title, outlined facts, the keep-going action pair, then the
 * episode panel and the channel's other shows.
 */
@Composable
fun ShowDetailScreen(
    slug: String,
    onBack: () -> Unit,
    onPlay: (String, Int, Int) -> Unit,
    onOpenShow: (String) -> Unit,
    viewModel: ShowDetailViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    recomp("Detail")
    LaunchedEffect(slug) {
        viewModel.loadShow(slug)
    }

    Scaffold(
        modifier = modifier,
        containerColor = Ds.colors.background,
        topBar = { DesenePlayTopBar(onBack = onBack) },
    ) { padding ->
        ShowDetailBody(
            onPlay = onPlay,
            onOpenShow = onOpenShow,
            viewModel = viewModel,
            padding = padding,
        )
    }
}

/**
 * The body of the screen: the skeleton while the show loads, then the page.
 *
 * It reads the one [ShowDetailUiState], so the swap happens inside this
 * composable and the shell above it (bar, scaffold) composes once per open.
 */
@Composable
private fun ShowDetailBody(
    onPlay: (String, Int, Int) -> Unit,
    onOpenShow: (String) -> Unit,
    viewModel: ShowDetailViewModel,
    padding: PaddingValues,
) {
    recomp("DetailBody")
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isFav = state.isFavorite
    val related = state.related
        val current = state.show
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                ShowDetailSkeleton()
            }
        } else {
                val s = current
            // Three passes over the episode list (up to 166 rows) on every
            // recomposition of the screen — favourite toggle, related shelf,
            // progress change. Keyed on the list, they run once per show load.
            val seasons = remember(s.episodes) { s.episodes.map { it.season }.distinct().sorted() }
            val watchedCount = remember(s.episodes) { s.episodes.count { it.completed } }
            val progress = remember(s.episodes) {
                if (s.episodes.isNotEmpty()) {
                    watchedCount.toFloat() / s.episodes.size.toFloat()
                } else {
                    0f
                }
            }
            val startEpisode = remember(s.episodes) {
                s.episodes.firstOrNull { !it.completed && it.available }
                    ?: s.episodes.firstOrNull { it.available }
            }

            // Hoisted here, not inside the section: the filter head is one list
            // item now, so its state has to outlive the head scrolling away.
            val episodeFilters = rememberEpisodeFilterState()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                item {
                    ShowDetailHeader(
                        show = s,
                        isFavorite = isFav,
                        progress = progress,
                        watchedCount = watchedCount,
                        seasons = seasons,
                        onToggleFavorite = { viewModel.toggleFavorite() },
                        onPlay = { season, number -> onPlay(s.id, season, number) },
                        startEpisode = startEpisode,
                    )
                }

                item {
                    CollapsibleDescription(
                        description = s.description,
                        modifier = Modifier.padding(
                            start = PhoneMetrics.Gutter,
                            end = PhoneMetrics.Gutter,
                            top = 22.dp,
                        ),
                    )
                }

                // The section emits its own items, so the rows below the head stay
                // lazy: a 166-episode show composes only the rows near the viewport.
                episodeSectionItems(
                    episodes = s.episodes,
                    onPlay = { season, number -> onPlay(s.id, season, number) },
                    filters = episodeFilters,
                )

                if (related.isNotEmpty()) {
                    item {
                        RelatedShowsSection(
                            related = related.take(RELATED_SHOWS_LIMIT),
                            onClick = { relatedShow -> onOpenShow(relatedShow.slug) },
                            modifier = Modifier.padding(top = 22.dp),
                        )
                    }
                }
            }
        }
}

/** The billboard: art ground, channel kicker, title, facts and the action pair. */
@Composable
private fun ShowDetailHeader(
    show: Show,
    isFavorite: Boolean,
    progress: Float,
    watchedCount: Int,
    seasons: List<Int>,
    onToggleFavorite: () -> Unit,
    onPlay: (Int, Int) -> Unit,
    startEpisode: Episode?,
) {
    val shape = RoundedCornerShape(PhoneMetrics.PanelRadius)
    val tint = DsChannelTint.of(show.channel).accent
    Box(
        modifier = Modifier
            .padding(horizontal = PhoneMetrics.Gutter)
            .fillMaxWidth()
            .heightIn(min = 380.dp)
            .clip(shape)
            .background(Ds.colors.surface)
            .border(1.dp, Ds.colors.glassLine, shape),
    ) {
        PhoneArtwork(
            imagePath = show.imagePath,
            title = show.title,
            modifier = Modifier.matchParentSize(),
            shape = shape,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Ds.colors.background.copy(alpha = 0.55f),
                        0.35f to Ds.colors.background.copy(alpha = 0.86f),
                        1f to Ds.colors.background.copy(alpha = 0.99f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PhoneKicker("Din lumea ${show.channel.displayLabel()}", color = tint)
            Text(
                text = show.title,
                style = Ds.type.displayLg,
                color = Ds.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhoneMetaPill(show.year.toString())
                PhoneMetaPill(
                    text = if (seasons.isNotEmpty()) {
                        "${show.episodeCount} ep. · ${seasons.size} sez."
                    } else {
                        "${show.episodeCount} episoade"
                    },
                )
                PhoneMetaPill(show.ageRating.label, tint = Ds.colors.green)
            }

            if (watchedCount > 0 && show.episodes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DsProgressTrack(fraction = progress, modifier = Modifier.weight(1f))
                    Text(
                        text = "$watchedCount/${show.episodes.size} VĂZUTE",
                        style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                        color = Ds.colors.muted,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhoneCta(
                    label = if (watchedCount > 0) "Continuă" else "Vizionează",
                    onClick = {
                        startEpisode?.let { ep -> onPlay(ep.season, ep.number) }
                    },
                    icon = AppIcons.Play,
                    enabled = startEpisode != null,
                    modifier = Modifier.weight(1f),
                )
                PhoneCta(
                    label = if (isFavorite) "În listă" else "Adaugă",
                    onClick = onToggleFavorite,
                    variant = PhoneCtaVariant.Glass,
                    icon = if (isFavorite) AppIcons.Check else AppIcons.Plus,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Description with the site's inline expand toggle. */
@Composable
fun CollapsibleDescription(
    description: String,
    modifier: Modifier = Modifier,
) {
    if (description.isBlank()) return

    var expanded by remember { mutableStateOf(false) }
    val isLong = description.length > DESCRIPTION_COLLAPSE_LIMIT
    val text = when {
        !isLong -> description
        expanded -> description
        else -> description.take(DESCRIPTION_COLLAPSE_LIMIT).trimEnd() + "…"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PhoneKicker("Despre", color = Ds.colors.cyan)
        Text(
            text = text,
            style = Ds.type.body,
            color = Ds.colors.muted,
        )
        if (isLong) {
            DsTextToggle(
                text = if (expanded) "Vezi mai puțin" else "Citește tot",
                onClick = { expanded = !expanded },
            )
        }
    }
}

/**
 * Standalone entry point for the episode section: a list of its own, for the
 * previews and UI tests that mount the section without a screen around it.
 *
 * `ShowDetailScreen` embeds [episodeSectionItems] in its own `LazyColumn`
 * instead, so the rows stay lazy under the show header. Both paths share one
 * implementation, so the section cannot drift between them.
 */
@Composable
fun EpisodeListSection(
    episodes: List<Episode>,
    onPlay: (season: Int, number: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filters = rememberEpisodeFilterState()
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        episodeSectionItems(
            episodes = episodes,
            onPlay = onPlay,
            filters = filters,
            headerTopPadding = 0.dp,
        )
    }
}

/** Episode row: mono number, name, availability and the watched mark. */
@Composable
fun EpisodeRow(
    episode: Episode,
    onPlay: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = episode.number.toString().padStart(2, '0'),
            style = Ds.type.eyebrow,
            color = Ds.colors.accent,
            modifier = Modifier.width(24.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = episode.name,
                style = Ds.type.titleSm,
                color = if (episode.completed) Ds.colors.muted else Ds.colors.text,
                minLines = 1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!episode.available) {
                Text(
                    text = "Indisponibil temporar",
                    style = Ds.type.meta,
                    color = Ds.colors.magenta,
                )
            }
        }

        if (episode.completed) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = episodeStatusLabel(episode.completed),
                tint = Ds.colors.green,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Icon(
                imageVector = AppIcons.Play,
                contentDescription = "Vizionează",
                tint = Ds.colors.muted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun episodeStatusLabel(completed: Boolean): String =
    if (completed) "Văzut" else "Nevăzut"

/** The channel's other shows, at poster size. */
@Composable
private fun RelatedShowsSection(
    related: List<Show>,
    onClick: (Show) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhoneSectionHeading(
            title = "Din același post",
            kicker = "MAI DEPARTE",
            trailing = if (related.size == 1) "1 titlu" else "${related.size} titluri",
            onTrailing = null,
            modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(related, key = { it.slug }) { show ->
                PhonePosterCard(
                    show = show,
                    onClick = { onClick(show) },
                    modifier = Modifier.width(126.dp),
                )
            }
        }
    }
}

/** Skeleton for a title whose row has not arrived yet. */
@Composable
fun ShowDetailSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(PhoneMetrics.Gutter),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(PhoneMetrics.PanelRadius))
                .background(Ds.colors.surfaceAlt),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(PhoneMetrics.CardRadius))
                    .background(Ds.colors.surfaceAlt),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Ds.colors.surfaceAlt),
                    )
                }
            }
        }
        DsLoader()
    }
}

