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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.PhoneArtwork
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneCtaVariant
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetaPill
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.components.PhoneTickerChars
import com.deseneplay.ui.components.PhoneTicker
import com.deseneplay.ui.components.PhoneTickerItem
import com.deseneplay.ui.components.PhoneWideCard
import com.deseneplay.ui.components.catalogOrder
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.orderedChannels
import com.deseneplay.ui.components.truncateAtWord
import com.deseneplay.ui.components.showCountLabel
import com.deseneplay.ui.components.tagline
import kotlin.random.Random
import com.deseneplay.ui.debug.recomp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.HomeViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel

/**
 * Home — the storefront, rebuilt on the two-canvas language.
 *
 * One dark page rather than a stack of glass panels: the billboard (poster
 * ground, mono kicker, Bebas title, outlined meta pills, pill CTAs), the pink
 * "ACUM ÎN EMISIE" strip, the continue rail, the four numbered channel worlds
 * and one poster shelf per channel. It is the phone reading of
 * `ui/tvx/site/SiteHomeScreen`, on the same tokens and the same copy deck.
 */
@Composable
fun HomeScreen(
    navController: NavHostController,
    viewModel: HomeViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    recomp("Home")
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val kidsMode by settingsViewModel.kidsMode.collectAsStateWithLifecycle()
    val continueEpisodes by viewModel.continueWatching.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val liveNow by viewModel.liveNow.collectAsStateWithLifecycle()

    if (isLoading && catalog.shows.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(PhoneMetrics.Gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(120.dp))
            PhoneKicker("Se aduce catalogul…", color = Ds.colors.gold)
            PhoneCta(
                label = "Reîncarcă",
                onClick = viewModel::refresh,
                variant = PhoneCtaVariant.Glass,
            )
        }
        return
    }

    val published = remember(catalog) { catalog.shows.filter { it.published } }
    val channels = remember(published) { orderedChannels(published) }
    // Grouped once per catalog emission: the shelves and the channel worlds ask
    // for the same slice, and filtering 85 shows inside every recomposition is
    // work the layout repeats for nothing.
    val byChannel = remember(published) { published.groupBy { it.channel } }
    val byId = remember(published) { published.associateBy { it.id } }

    if (published.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(140.dp))
            PhoneKicker("Se aduce catalogul…", color = Ds.colors.gold)
            Text(
                text = "Primele desene ajung în câteva secunde.",
                style = Ds.type.bodySm,
                color = Ds.colors.muted,
            )
            PhoneCta(
                label = "Reîncarcă",
                onClick = viewModel::refresh,
                variant = PhoneCtaVariant.Glass,
            )
        }
        return
    }
    // The billboard turns in place: one press moves to the next poster in a
    // per-day order, so every series gets a turn before the ring repeats.
    // The order is seeded by the day rather than drawn per process: an unseeded
    // shuffle gave every cold start a different hero, so the app downloaded a
    // fresh full-size poster each launch and never hit the image disk cache.
    val ring = remember(published) { published.shuffled(Random(heroSeed())) }
    var heroIndex by remember(published) { mutableStateOf(0) }
    val hero = ring.getOrNull(heroIndex % ring.size.coerceAtLeast(1))

    val tickerItems = remember(liveNow, published) {
        val live = liveNow.mapNotNull { item ->
            item.now?.let { slot ->
                PhoneTickerItem(
                    label = "${slot.showTitle.uppercase()} · ${item.channel.displayLabel().uppercase()}"
                        .truncateAtWord(PhoneTickerChars),
                    slug = slot.showSlug,
                )
            }
        }
        if (live.isNotEmpty()) {
            live.take(1)
        } else {
            published.take(1).map { show ->
                PhoneTickerItem(
                    label = "${show.title.uppercase()} · ${show.channel.displayLabel().uppercase()}"
                        .truncateAtWord(PhoneTickerChars),
                    slug = show.slug,
                )
            }
        }
    }

    // One remembered callback per action. An inline lambda is a new instance on
    // every recomposition, and a child that receives an unstable lambda cannot
    // skip, so every ticker or favourite change re-ran the whole page.
    val openShow: (String) -> Unit = remember(navController) {
        { slug -> navController.navigate(Screen.ShowDetail(slug).route) }
    }
    val openChannel: (Channel) -> Unit = remember(navController) {
        { channel -> navController.navigate(Screen.Channel(channel.name).route) }
    }
    val toggleFavorite: (String) -> Unit = remember(viewModel) {
        { id -> viewModel.toggleFavorite(id) }
    }
    val playShow: (Show) -> Unit = remember(navController) {
        { show ->
            val next = show.episodes.firstOrNull { it.available }
            if (next != null) {
                navController.navigate(Screen.Watch(show.id, next.season, next.number).route)
            } else {
                navController.navigate(Screen.ShowDetail(show.slug).route)
            }
        }
    }
    val nextHero: () -> Unit = remember { { heroIndex += 1 } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        // ── Billboard + live strip ───────────────────────────────────────────
        item {
            Column(
                modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hero != null) {
                    HomeBillboard(
                        show = hero,
                        saved = hero.id in favoriteIds,
                        onDiscover = remember(hero.id, openShow) { { openShow(hero.slug) } },
                        onMyList = remember(hero.id, toggleFavorite) { { toggleFavorite(hero.id) } },
                        onPlay = remember(hero, playShow) { { playShow(hero) } },
                        onSurprise = nextHero,
                    )
                }
                PhoneTicker(item = tickerItems.firstOrNull(), onShow = openShow)
            }
        }

        // ── Continue watching ────────────────────────────────────────────────
        if (continueEpisodes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhoneSectionHeading(
                        title = "Continuă de unde ai rămas",
                        kicker = "PENTRU TINE",
                        modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(continueEpisodes, key = { "${it.showId}-${it.season}-${it.number}" }) { episode ->
                            val show = byId[episode.showId]
                            PhoneWideCard(
                                title = show?.title ?: episode.name,
                                subtitle = episode.name,
                                imagePath = show?.imagePath.orEmpty(),
                                tag = "S${episode.season} E${episode.number}",
                                onClick = remember(episode, navController) {
                                    {
                                        navController.navigate(
                                            Screen.Watch(
                                                episode.showId,
                                                episode.season,
                                                episode.number,
                                            ).route,
                                        )
                                    }
                                },
                                modifier = Modifier.width(248.dp),
                            )
                        }
                    }
                }
            }
        }

        // ── Channel worlds ───────────────────────────────────────────────────
        if (channels.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PhoneKicker("Alege canalul copilăriei tale")
                        Text(
                            text = "Pe ce canal începea aventura?",
                            style = Ds.type.displayMd,
                            color = Ds.colors.text,
                        )
                        Text(
                            text = "${published.size} desene · ${channels.size} lumi de explorat",
                            style = Ds.type.bodySm,
                            color = Ds.colors.muted,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(channels, key = { it.name }) { channel ->
                            val world = byChannel[channel].orEmpty()
                            PhoneChannelWorld(
                                channel = channel,
                                count = world.size,
                                first = world.getOrNull(0),
                                second = world.getOrNull(1),
                                third = world.getOrNull(2),
                                onOpen = openChannel,
                            )
                        }
                    }
                }
            }
        }

        // ── One shelf per channel ────────────────────────────────────────────
        channels.forEach { channel ->
            val shows = byChannel[channel].orEmpty()
            item(key = "shelf-${channel.name}") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // No number chip and no kicker: "01" adds nothing beside a
                    // 48 px channel name, and "DIN LUMEA JETIX" above "Jetix"
                    // only says the heading twice.
                    PhoneSectionHeading(
                        title = channel.displayLabel(),
                        accent = DsChannelTint.of(channel).accent,
                        trailing = showCountLabel(shows.size).uppercase(),
                        onTrailing = remember(channel, openChannel) { { openChannel(channel) } },
                        modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(shows.take(12), key = { it.slug }) { show ->
                            PhonePosterCard(
                                show = show,
                                kidsMode = kidsMode,
                                onClick = remember(show.slug, openShow) { { openShow(show.slug) } },
                                modifier = Modifier.width(138.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The opening billboard: the featured poster as the ground, the copy over a
 * bottom scrim, the outlined meta pills and the pill CTAs. "Surprinde-mă" turns
 * the billboard rather than navigating away, exactly like the 10-foot hero.
 */
@Composable
private fun HomeBillboard(
    show: Show,
    saved: Boolean,
    onDiscover: () -> Unit,
    onMyList: () -> Unit,
    onPlay: () -> Unit,
    onSurprise: () -> Unit,
) {
    recomp("Billboard")
    val shape = RoundedCornerShape(PhoneMetrics.PanelRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 430.dp)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .border(1.dp, Ds.colors.muted, RoundedCornerShape(3.dp)),
                )
                PhoneKicker("Un pic de nostalgie. O lume de imaginație.", maxLines = 2)
            }

            Text(
                text = show.title,
                style = Ds.type.displayXl,
                color = Ds.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhoneMetaPill(show.year.toString())
                PhoneMetaPill("${show.episodeCount} episoade")
                PhoneMetaPill(
                    text = show.channel.displayLabel().uppercase(),
                    tint = DsChannelTint.of(show.channel).accent,
                )
            }

            Text(
                text = show.description,
                style = Ds.type.bodySm,
                color = Ds.colors.muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhoneCta(
                    label = "Descoperă",
                    onClick = onDiscover,
                    icon = AppIcons.Play,
                    modifier = Modifier.weight(1f),
                )
                PhoneCta(
                    label = if (saved) "În listă" else "Lista mea",
                    onClick = onMyList,
                    variant = PhoneCtaVariant.Glass,
                    icon = if (saved) AppIcons.Check else AppIcons.Plus,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SURPRINDE-MĂ ↻",
                    style = Ds.type.eyebrow.copy(letterSpacing = 0.8.sp),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .heightIn(min = PhoneMetrics.MinTarget)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .clickable(role = Role.Button, onClick = onSurprise)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "ÎNCEPE EPISODUL →",
                    style = Ds.type.eyebrow.copy(letterSpacing = 0.8.sp),
                    color = Ds.colors.accent,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .heightIn(min = PhoneMetrics.MinTarget)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .clickable(role = Role.Button, onClick = onPlay)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** A numbered channel world: tint, promise, count and a fanned poster stack. */
@Composable
private fun PhoneChannelWorld(
    channel: Channel,
    count: Int,
    first: Show?,
    second: Show?,
    third: Show?,
    onOpen: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    recomp("ChannelWorld")
    val tint = DsChannelTint.of(channel).accent
    PhoneCard(
        onClick = { onOpen(channel) },
        modifier = modifier.width(252.dp).height(170.dp),
        shape = RoundedCornerShape(PhoneMetrics.PanelRadius),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The channel's own number chip is gone: it labelled the card
                // twice and read as decoration next to the name.
                Spacer(Modifier.weight(1f))
                Text(text = "↘", style = Ds.type.titleMd, color = tint)
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = channel.displayLabel(),
                style = Ds.type.displayMd,
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = channel.tagline(),
                style = Ds.type.meta,
                color = Ds.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = showCountLabel(count),
                    style = Ds.type.meta,
                    color = tint,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.size(width = 78.dp, height = 44.dp)) {
                    first?.let { show ->
                        PhoneArtwork(
                            imagePath = show.imagePath,
                            title = show.title,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(width = 30.dp, height = 44.dp),
                            shape = RoundedCornerShape(5.dp),
                            rotation = -4f,
                        )
                    }
                    second?.let { show ->
                        PhoneArtwork(
                            imagePath = show.imagePath,
                            title = show.title,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 22.dp)
                                .size(width = 30.dp, height = 44.dp),
                            shape = RoundedCornerShape(5.dp),
                            rotation = 2f,
                        )
                    }
                    third?.let { show ->
                        PhoneArtwork(
                            imagePath = show.imagePath,
                            title = show.title,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(width = 30.dp, height = 44.dp),
                            shape = RoundedCornerShape(5.dp),
                            rotation = 5f,
                        )
                    }
                }
            }
        }
    }
}


/**
 * Seed for the per-day billboard order: one new order each calendar day, so the
 * first poster of a launch is the same all day and its file is already cached.
 */
private fun heroSeed(): Int = (System.currentTimeMillis() / 86_400_000L).toInt()
