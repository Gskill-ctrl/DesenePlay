package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.truncateAtWord
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.HomeViewModel

/**
 * TV Canale — `ui-rework/02 · Home · canale.png`.
 *
 * Each channel is one shelf: the numbered kicker, channel name, tagline and
 * "Toate desenele" live above six large posters on a 28 px gutter. A fixed
 * "ACUM ÎN EMISIE" strip closes the frame, exactly like the reference. The page
 * deliberately has no oversized "CANALE" masthead: the frame starts with the
 * first channel.
 */
@Composable
fun SiteChannelsScreen(
    navController: NavHostController,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()
    val published = remember(catalog) { catalog.shows.filter { it.published } }
    val state = remember(published, isLoading, refreshFailed) {
        SiteChannelsViewState.from(
            shows = published,
            isLoading = isLoading,
            refreshFailed = refreshFailed,
        )
    }

    val tickerStrip = remember(published) {
        SiteTickerStrip(
            published.take(3).map { show ->
                SiteTickerItem(
                    label = "${show.title.uppercase()} · ${show.channel.displayLabel().uppercase()}"
                        .truncateAtWord(TickerLabelChars),
                    slug = show.slug,
                )
            },
        )
    }

    val entryFocus = remember { FocusRequester() }
    TvxEntryFocus(entryFocus, state.shelves.size)

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        if (state.phase != SiteChannelsPhase.Content) {
            val showRetry = SiteChannelsAction.Retry in state.actions
            val showCatalog = SiteChannelsAction.Catalog in state.actions
            val primaryIsRetry =
                showRetry && state.entryFocusTarget == SiteChannelsFocusTarget.Retry
            val openCatalog: () -> Unit = {
                navController.navigateSiteRoute(Screen.Catalog.route)
            }
            SiteStatePanel(
                modifier = Modifier.weight(1f),
                kicker = when (state.phase) {
                    SiteChannelsPhase.Loading -> "CANALE"
                    SiteChannelsPhase.Error -> "CONEXIUNE"
                    else -> "ARHIVĂ"
                },
                title = when (state.phase) {
                    SiteChannelsPhase.Loading -> "SE ADUC CANALELE"
                    SiteChannelsPhase.Error -> "CANALELE NU AU PUTUT FI ÎNCĂRCATE"
                    else -> "NICIO LUME PUBLICATĂ"
                },
                message = when (state.phase) {
                    SiteChannelsPhase.Loading -> "Catalogul se actualizează. Poți deschide Desene chiar acum."
                    SiteChannelsPhase.Error -> "Reîncarcă arhiva sau continuă din catalogul complet."
                    else -> "Nu există canale publicate. Reîncarcă sau deschide catalogul."
                },
                primaryLabel = if (primaryIsRetry) "Reîncarcă" else "Vezi catalogul",
                onPrimary = if (primaryIsRetry) viewModel::refresh else openCatalog,
                primaryFocus = entryFocus,
                secondaryLabel = if (primaryIsRetry && showCatalog) "Vezi catalogul" else null,
                onSecondary = if (primaryIsRetry && showCatalog) openCatalog else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                // Clears the pinned ticker at maximum scroll (ticket 05).
                contentPadding = PaddingValues(
                    start = 48.dp,
                    end = 66.dp,
                    top = 0.dp,
                    bottom = SiteMetrics.TickerHeight + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(30.dp),
            ) {
                itemsIndexed(state.shelves, key = { _, shelf -> shelf.channel.name }) { _, shelf ->
                    ChannelShelf(
                        shelf = shelf,
                        savedIds = favoriteIds,
                        onAll = { navController.navigate(shelf.allRoute) },
                        onShow = { route -> navController.navigate(route) },
                        focusRequester = if (shelf == state.entryShelf) entryFocus else null,
                    )
                }
            }
        }

        if (tickerStrip.items.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                SiteTicker(
                    strip = tickerStrip,
                    onShow = { slug -> navController.navigate(Screen.ShowDetail(slug).route) },
                )
            }
        }
    }
}

private fun shelfTagline(channel: Channel): String = when (channel) {
    Channel.Jetix -> "Aventuri, superputeri și încă un episod înainte de teme."
    Channel.CartoonNetwork -> "Personaje trăsnite și povești pe care le recunoști din primul cadru."
    Channel.Minimax -> "Povești blânde pentru cei mici, cu eroi de care te îndrăgostești."
    Channel.Boomerang -> "Clasicii se întorc. Generații întregi au crescut cu ei."
    Channel.Unknown -> "Un canal plin de povești."
}

@Composable
private fun ChannelShelf(
    shelf: SiteChannelShelf,
    savedIds: Set<String>,
    onAll: () -> Unit,
    onShow: (String) -> Unit,
    focusRequester: FocusRequester?,
) {
    val channel = shelf.channel
    val accent = DsChannelTint.of(channel).accent
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = shelf.numberLabel,
                    style = siteMono(13, tracking = 0.6f),
                    color = accent,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DIN LUMEA ${channel.displayLabel().uppercase()}",
                    style = siteMono(10, tracking = 1.8f),
                    color = accent,
                )
                Text(
                    text = channel.displayLabel().uppercase(),
                    style = siteDisplay(34),
                    color = Ds.colors.text,
                )
                Text(
                    text = shelfTagline(channel),
                    style = siteBody(12, 18),
                    color = Ds.colors.muted,
                )
            }
            SiteCard(
                onClick = onAll,
                shape = RoundedCornerShape(999.dp),
                background = Ds.colors.glass,
                borderColor = Ds.colors.line,
                focusColor = Ds.colors.focus,
            ) {
                Text(
                    text = shelf.allLabel,
                    style = siteBody(12, 18, FontWeight.Bold),
                    color = Ds.colors.text,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                )
            }
        }

        Spacer(Modifier.height(50.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            shelf.visibleShows.forEach { show ->
                ShelfPoster(
                    show = show,
                    saved = show.id in savedIds,
                    onClick = { onShow(shelf.showRoute(show)) },
                    modifier = Modifier.weight(1f),
                    focusRequester = if (show == shelf.visibleShows.first()) focusRequester else null,
                )
            }
            repeat(shelf.spacerCount) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** One 2:3 shelf poster: artwork, episode pill, title, year · channel, save. */
@Composable
private fun ShelfPoster(
    show: Show,
    saved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        background = Color.Transparent,
        borderColor = Color.Transparent,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .background(Ds.colors.surfaceAlt, RoundedCornerShape(14.dp)),
            ) {
                SiteArtwork(
                    showTitle = show.title,
                    imagePath = show.imagePath,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(14.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = show.ageRating.label,
                        style = siteMono(11, tracking = 0.4f),
                        color = Ds.colors.green,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${show.episodeCount} episoade",
                        style = siteBody(10, 14),
                        color = Ds.colors.text,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = show.title,
                style = siteBody(18, 23, FontWeight.Bold),
                color = Ds.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${show.year} · ${show.channel.displayLabel().uppercase()}"
                        .truncateAtWord(CardMetaChars),
                    style = siteMono(11, tracking = 0.5f),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(1.dp, if (saved) Ds.colors.cyan else Ds.colors.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (saved) AppIcons.Check else AppIcons.Plus,
                        contentDescription = null,
                        tint = if (saved) Ds.colors.cyan else Ds.colors.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
