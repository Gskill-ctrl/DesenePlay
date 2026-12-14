package com.deseneplay.ui.tvx.site

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.catalogOrder
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.orderedChannels
import com.deseneplay.ui.components.tagline
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.HomeViewModel

/**
 * TV channel page (`channel/{channel}`), in the site composition.
 *
 * The reference shelf links here from every channel card. It keeps the shared
 * header, leads with the channel's tint and tagline, then shows the channel's
 * catalogue as the same seven-column poster grid as Desene. A missing channel
 * or an empty shelf offers real routes back to Canale and Desene, so the page
 * is never a dead end.
 */
@Composable
fun SiteChannelScreen(
    name: String,
    navController: NavHostController,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()
    val channel = remember(name) {
        Channel.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
    val published = remember(catalog) { catalog.shows.filter { it.published } }
    val shows = remember(published, channel) {
        published.filter { it.channel == channel }
    }
    val channelCount = remember(published) { orderedChannels(published).size }
    val viewState = remember(isLoading, refreshFailed, channel, published) {
        SiteChannelViewState(
            isLoading = isLoading,
            refreshFailed = refreshFailed,
            hasChannel = channel != null,
            hasPublishedShows = published.isNotEmpty(),
        )
    }
    val controller = remember(navController, viewModel) {
        SiteChannelController(
            openChannels = { navController.navigateSiteRoute(Screen.Channels.route) },
            openCatalog = { navController.navigateSiteRoute(Screen.Catalog.route) },
            refreshCatalog = viewModel::refresh,
            popBack = { navController.popBackStack() },
        )
    }

    val entryFocus = remember { FocusRequester() }
    // Key by phase, not target: Loading and Error share the same CTA, but
    // moving from one panel to the other replaces the focus node and must
    // request entry focus again.
    TvxEntryFocus(entryFocus, key = viewState.phase)

    BackHandler { controller.onBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        if (viewState.phase == SiteChannelPhase.Loading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TvxLoading("Se aduce canalul…")
                    SiteButton(
                        label = "Toate canalele",
                        onClick = controller::onAllChannels,
                        focusRequester = entryFocus,
                    )
                }
            }
        } else if (viewState.phase == SiteChannelPhase.Error) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "CANALUL NU S-A ÎNCĂRCAT",
                        style = siteMono(12, tracking = 1.6f),
                        color = Ds.colors.gold,
                    )
                    Text(
                        text = "Nu am putut actualiza ${channel?.displayLabel() ?: name} acum. Verifică conexiunea și încearcă din nou.",
                        style = siteBody(15, 22),
                        color = Ds.colors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SiteButton(
                            label = "Toate canalele",
                            onClick = controller::onAllChannels,
                            focusRequester = entryFocus,
                        )
                        SiteButton(
                            label = "Reîncarcă",
                            onClick = controller::onReload,
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }
        } else if (viewState.phase == SiteChannelPhase.Missing) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "CANALUL NU EXISTĂ",
                        style = siteMono(12, tracking = 1.6f),
                        color = Ds.colors.gold,
                    )
                    Text(
                        text = "Nu am găsit canalul „$name” în catalog.",
                        style = siteBody(15, 22),
                        color = Ds.colors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SiteButton(
                            label = "Toate canalele",
                            onClick = controller::onAllChannels,
                            focusRequester = entryFocus,
                        )
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = controller::onCatalog,
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }
        } else if (viewState.phase == SiteChannelPhase.Empty) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "CANALUL NU ARE TITLURI ÎNCĂ",
                        style = siteMono(12, tracking = 1.6f),
                        color = Ds.colors.gold,
                    )
                    Text(
                        text = "Catalogul nu are desene publicate pentru acest canal. Alege alt canal, deschide catalogul sau reîncarcă.",
                        style = siteBody(15, 22),
                        color = Ds.colors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = controller::onCatalog,
                            focusRequester = entryFocus,
                        )
                        SiteButton(
                            label = "Toate canalele",
                            onClick = controller::onAllChannels,
                            variant = SiteButtonVariant.Secondary,
                        )
                        SiteButton(
                            label = "Reîncarcă",
                            onClick = controller::onReload,
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }
        } else {
        val activeChannel = channel ?: Channel.Unknown
        val tint = DsChannelTint.of(activeChannel).accent
        val shape = RoundedCornerShape(24.dp)
        val showRows = remember(shows) { shows.chunked(7) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 24.dp, bottom = 38.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BreadcrumbAction("Canale", controller::onAllChannels)
                    Text(text = "›", style = siteBody(13, 18), color = Ds.colors.muted)
                    Text(
                        text = activeChannel.displayLabel(),
                        style = siteBody(13, 18),
                        color = tint,
                    )
                    Spacer(Modifier.weight(1f))
                    BreadcrumbAction("Reîncarcă", controller::onReload)
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                listOf(tint.copy(alpha = 0.18f), Ds.colors.surface, Ds.colors.backgroundAlt),
                            ),
                        )
                        .border(1.dp, tint.copy(alpha = 0.35f), shape)
                        .padding(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CANALUL ${"%02d".format(activeChannel.catalogOrder())} · ${channelCount} CANALE",
                            style = siteMono(11, tracking = 2f),
                            color = tint,
                        )
                        Text(
                            text = activeChannel.displayLabel(),
                            style = siteDisplay(64),
                            color = Ds.colors.text,
                        )
                        Text(
                            text = activeChannel.tagline(),
                            style = siteBody(17, 24, FontWeight.Bold),
                            color = tint,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = when (activeChannel) {
                                Channel.Jetix ->
                                    "Eroii intră în acțiune. Aici găsești poveștile cu cei mai curajoși protagoniști ai copilăriei."
                                Channel.CartoonNetwork ->
                                    "Imaginație fără pauză. Serialele care au făcut istorie pe micul ecran, toate într-un singur loc."
                                Channel.Minimax ->
                                    "Povești cu suflet mare. Personaje blânde, lecții mici și aventuri pentru toată familia."
                                else ->
                                    "Clasicii se întorc. Reîntâlnește-te cu desenele care au crescut generații întregi."
                            },
                            style = siteBody(14, 22),
                            color = Ds.colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(30.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${shows.size}",
                            style = siteDisplay(84),
                            color = tint,
                        )
                        Text(
                            text = "DESENE ÎN CATALOG",
                            style = siteMono(10, tracking = 1.4f),
                            color = Ds.colors.muted,
                        )
                        Spacer(Modifier.height(14.dp))
                        SiteButton(
                            label = "Toate desenele",
                            onClick = controller::onCatalog,
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TOATE DESENELE ${activeChannel.displayLabel().uppercase()}",
                            style = siteDisplay(30),
                            color = Ds.colors.text,
                        )
                        Text(
                            text = "Fiecare poster deschide serialul, cu episoadele și acțiunile lui.",
                            style = siteBody(13, 20),
                            color = Ds.colors.muted,
                        )
                    }
                    Text(
                        text = "${shows.size} TITLURI",
                        style = siteMono(11, tracking = 1.4f),
                        color = tint,
                    )
                }
            }

            if (shows.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "NICIUN TITLU PE ACEST CANAL",
                            style = siteMono(12, tracking = 1.6f),
                            color = Ds.colors.muted,
                        )
                        Text(
                            text = "Catalogul nu are încă desene publicate pentru ${activeChannel.displayLabel()}. Revino după următoarea actualizare.",
                            style = siteBody(14, 20),
                            color = Ds.colors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SiteButton(
                                label = "Vezi catalogul",
                                onClick = controller::onCatalog,
                                focusRequester = entryFocus,
                            )
                            SiteButton(
                                label = "Toate canalele",
                                onClick = controller::onAllChannels,
                                variant = SiteButtonVariant.Secondary,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(showRows, key = { _, row -> "channel-${row.first().id}" }) { index, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { show ->
                            ChannelPoster(
                                show = show,
                                onClick = {
                                    navController.navigate(Screen.ShowDetail(show.slug).route)
                                },
                                modifier = Modifier.weight(1f),
                                focusRequester = if (index == 0 && show == row.first()) entryFocus else null,
                            )
                        }
                        repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BreadcrumbAction(label: String, onClick: () -> Unit) {
    SiteCard(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        background = androidx.compose.ui.graphics.Color.Transparent,
        borderColor = androidx.compose.ui.graphics.Color.Transparent,
        focusColor = Ds.colors.focus,
    ) {
        Text(
            text = label,
            style = siteBody(13, 18),
            color = Ds.colors.muted,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ChannelPoster(
    show: Show,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onClick,
        modifier = modifier,
        background = Ds.colors.surface,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(Ds.colors.surfaceAlt),
            ) {
                SiteArtwork(
                    showTitle = show.title,
                    imagePath = show.imagePath,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = show.ageRating.label,
                        style = siteMono(11, tracking = 0.4f),
                        color = Ds.colors.green,
                    )
                }
            }
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = show.title,
                    style = siteBody(14, 20, FontWeight.Bold),
                    color = Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${show.year} · ${show.episodeCount} episoade",
                    style = siteMono(10, tracking = 0.5f),
                    color = Ds.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}
