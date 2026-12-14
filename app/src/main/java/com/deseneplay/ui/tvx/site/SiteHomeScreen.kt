package com.deseneplay.ui.tvx.site

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.catalogOrder
import com.deseneplay.ui.components.truncateAtWord
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.orderedChannels
import com.deseneplay.ui.components.showCountLabel
import com.deseneplay.ui.components.tagline
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.HomeViewModel
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * One turn of the hero billboard: the series the copy, the CTAs and the reactive
 * ground describe, plus the turn that keys the copy sweep.
 *
 * [turn] is part of the identity so a turn always animates: the ring wraps, so
 * it can land back on the title the viewer just left, and re-rendering the same
 * copy with no transition would read as a dead press.
 */
@Immutable
data class HomeHeroFrame(
    val turn: Int,
    val show: Show,
)

/**
 * The opening billboard: the storefront's own pick — the longest published
 * series. The ring starts on it and supplies its own peers.
 */
internal fun homeHeroOpening(published: List<Show>): HomeHeroFrame? {
    val show = published.maxByOrNull { it.episodeCount } ?: published.firstOrNull() ?: return null
    return HomeHeroFrame(turn = 0, show = show)
}

/**
 * The order the ring walks the catalog in: shuffled once per visit to Home, so
 * the billboard cycles through every series without repeats until the carousel
 * wraps. A known order also means the poster already composed on the far side
 * of the stage is always the next one in, which is what keeps a turn's incoming
 * artwork warm.
 */
internal fun heroCarouselOrder(
    published: List<Show>,
    random: Random = Random.Default,
): List<Show> = published.shuffled(random)

/**
 * The ring's track: the visit's carousel order without the series that carry no
 * poster file. gradientslider's carousel is an image list, and a card with no
 * artwork is an empty slot — the collage never showed one either.
 *
 * A catalog where nothing has artwork falls back to the full order, so the
 * billboard still has something to turn.
 */
internal fun heroCarouselPool(order: List<Show>): List<Show> {
    val withArt = order.filter { it.imagePath.isNotBlank() }
    return withArt.ifEmpty { order }
}

/**
 * TV Home — `ui-rework/01 · Home - No History.png & 02 · Home · canale.png`.
 *
 * The 1920 x 1080 composition, live: the featured billboard with its collage
 * and three CTAs, the four numbered channel worlds, and the "ACUM ÎN EMISIE"
 * strip pinned to the bottom. Everything focusable is a [SiteCard], so the ring
 * and the click sound are identical across the page.
 */
@Composable
fun SiteHomeScreen(
    navController: NavHostController,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val liveNow by viewModel.liveNow.collectAsStateWithLifecycle()

    val published = remember(catalog) { catalog.shows.filter { it.published } }
    val channels = remember(published) { orderedChannels(published) }
    val opening = remember(published) { homeHeroOpening(published) }
    // The billboard turns in place: "Surprinde-mă" reveals a new random series
    // inside the hero cards rather than navigating away, so the ring stays on
    // the button and the next press is one move away.
    var heroFrame by remember(opening) { mutableStateOf(opening) }
    val tickerStrip = remember(liveNow, published) {
        val live = liveNow.mapNotNull { liveItem ->
            liveItem.now?.let { slot ->
                SiteTickerItem(
                    // Word boundary, not a character clip: the channel is the
                    // token that tells two entries apart, so it survives whole.
                    label = "${slot.showTitle.uppercase()} · ${liveItem.channel.displayLabel().uppercase()}"
                        .truncateAtWord(TickerLabelChars),
                    slug = slot.showSlug,
                )
            }
        }
        SiteTickerStrip(
            if (live.isNotEmpty()) {
                live.take(3)
            } else {
                published.take(3).map { show ->
                    SiteTickerItem(
                        label = "${show.title.uppercase()} · ${show.channel.displayLabel().uppercase()}"
                            .truncateAtWord(TickerLabelChars),
                        slug = show.slug,
                    )
                }
            },
        )
    }

    val entryFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Keyed on the opening frame, not the current one: a billboard turn must not
    // pull the ring off "Surprinde-mă" back onto the first CTA.
    TvxEntryFocus(entryFocus, opening?.show?.id)
    val heroOrder = remember(published) { heroCarouselOrder(published) }
    val pool = remember(heroOrder) { heroCarouselPool(heroOrder) }
    // The ring is the billboard's source of truth: whatever poster settles at the
    // centre becomes the frame the copy, the CTAs and the reactive ground read.
    val onHeroActive: (Show) -> Unit = { active ->
        val current = heroFrame
        if (current == null || current.show.slug != active.slug) {
            heroFrame = HomeHeroFrame(turn = (current?.turn ?: 0) + 1, show = active)
        }
    }

    // Focus search only scrolls a target into view, so coming back up to a CTA
    // inside the billboard used to leave its top scrolled off. Any hero control
    // taking the ring restores the whole billboard.
    val onHeroFocus: () -> Unit = {
        if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
            scope.launch { listState.animateScrollToItem(0) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        val frame = heroFrame
        if (frame == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvxLoading("Se aduce catalogul…")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // The focused action always navigates somewhere real;
                        // retry stays available as the secondary choice.
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = { navController.navigateSiteRoute(Screen.Catalog.route) },
                            focusRequester = entryFocus,
                        )
                        SiteButton(
                            label = "Reîncarcă",
                            onClick = viewModel::refresh,
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                // The ticker is pinned below this list. Its height plus its
                // bottom margin is the scroll container's bottom padding, so
                // the last row can never settle under the bar: the audit found
                // focus landing on a card at y=987-1045 that the bar covered.
                contentPadding = PaddingValues(
                    start = 73.dp,
                    end = 73.dp,
                    top = 0.dp,
                    bottom = SiteMetrics.TickerHeight + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(54.dp),
            ) {
                item {
                    HomeBillboard(
                        frame = frame,
                        saved = frame.show.id in favoriteIds,
                        entryFocus = entryFocus,
                        onHeroFocus = onHeroFocus,
                        onDiscover = {
                            navController.navigate(Screen.ShowDetail(frame.show.slug).route)
                        },
                        onMyList = { viewModel.toggleFavorite(frame.show.id) },
                        pool = pool,
                        onActiveShow = onHeroActive,
                        onPlay = {
                            // mediaUrl is empty until the player resolves the
                            // signed URL, so gate on the catalog's own flag.
                            val next = frame.show.episodes.firstOrNull { it.available }
                            if (next != null) {
                                navController.navigate(
                                    Screen.Watch(
                                        showId = frame.show.id,
                                        season = next.season,
                                        episode = next.number,
                                    ).route,
                                )
                            } else {
                                navController.navigate(Screen.ShowDetail(frame.show.slug).route)
                            }
                        },
                    )
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 94.dp)) {
                        Spacer(Modifier.height(9.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ALEGE CANALUL COPILĂRIEI TALE",
                                    style = siteMono(11, tracking = 2f),
                                    color = Ds.colors.cyan,
                                )
                                Text(
                                    text = "Pe ce canal începea aventura?",
                                    style = siteDisplay(34),
                                    color = Ds.colors.text,
                                )
                                Text(
                                    text = "Știi deja unde găsești personajele preferate. Alege lumea în care vrei să revii.",
                                    style = siteBody(15, 22),
                                    color = Ds.colors.muted,
                                )
                            }
                            Text(
                                text = "${published.size} desene · ${channels.size} lumi de explorat",
                                style = siteBody(13, 20).copy(fontWeight = FontWeight.Medium),
                                color = Ds.colors.muted,
                            )
                        }
                        Spacer(Modifier.height(31.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(94.dp)) {
                            channels.forEach { channel ->
                                SiteChannelCard(
                                    channel = channel,
                                    shows = published.filter { it.channel == channel },
                                    onClick = {
                                        navController.navigate(Screen.Channel(channel.name).route)
                                    },
                                    modifier = Modifier.width(326.dp),
                                )
                            }
                        }
                    }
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

// ─────────────────────────────────────────────────────────────────────────────
// Billboard
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun HomeBillboard(
    frame: HomeHeroFrame,
    pool: List<Show>,
    saved: Boolean,
    entryFocus: FocusRequester,
    onHeroFocus: () -> Unit,
    onActiveShow: (Show) -> Unit,
    onDiscover: () -> Unit,
    onMyList: () -> Unit,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(SiteMetrics.HeroRadius)
    val cyan = Ds.colors.cyan
    val controller = remember { HeroCarouselController() }
    // The ring takes no focus, and the circle sits inside the ring's box below
    // the CTA row, where geometric search sends Right to the header instead.
    // Both ends of that move are named, so Right from "Surprinde-mă" reaches
    // the circle and Left comes back.
    val surpriseFocus = remember { FocusRequester() }
    val circleFocus = remember { FocusRequester() }
    val nextCircle: (KeyEvent) -> Boolean = { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
            runCatching { circleFocus.requestFocus() }
            true
        } else {
            false
        }
    }
    val prevSurprise: (KeyEvent) -> Boolean = { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
            runCatching { surpriseFocus.requestFocus() }
            true
        } else {
            false
        }
    }
    val paletteStore = rememberHeroPaletteStore()
    val startIndex = remember(pool, frame.show.slug) {
        pool.indexOfFirst { it.slug == frame.show.slug }.coerceAtLeast(0)
    }
    val palette = rememberHeroPalette(frame.show.imagePath, startIndex, paletteStore)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(640.dp)
            .clip(shape)
            .background(Ds.colors.surface)
            .border(1.dp, Ds.colors.glassLine, shape),
    ) {
        // gradientslider's reactive canvas: the centred poster's own palette,
        // drifting behind the collage instead of a fixed cyan wash.
        ReactiveHeroGradient(
            palette = palette,
            modifier = Modifier.matchParentSize(),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 46.dp, top = 44.dp, end = 40.dp, bottom = 24.dp),
        ) {
            Column(modifier = Modifier.width(760.dp)) {
                Spacer(Modifier.height(28.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.dp, Ds.colors.muted, RoundedCornerShape(3.dp)),
                    )
                    Text(
                        text = "UN PIC DE NOSTALGIE. O LUME DE IMAGINAȚIE.",
                        style = siteMono(11, tracking = 2f),
                        color = cyan,
                    )
                }

                Spacer(Modifier.height(10.dp))

                HeroCarouselSwap(frame, label = "hero-billboard-copy") { turn ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = turn.show.title,
                            style = siteDisplay(86, tracking = -1f),
                            color = Ds.colors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(Modifier.height(20.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SiteMetaPill(turn.show.year.toString())
                            SiteMetaPill("${turn.show.episodeCount} episoade")
                        }

                        Spacer(Modifier.height(26.dp))

                        Text(
                            text = turn.show.description,
                            style = siteBody(16, 28),
                            color = Ds.colors.muted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SiteButton(
                        label = "Descoperă",
                        onClick = onDiscover,
                        icon = AppIcons.Play,
                        focusRequester = entryFocus,
                        modifier = Modifier.onFocusChanged { if (it.isFocused) onHeroFocus() },
                    )
                    SiteButton(
                        label = if (saved) "În listă" else "Lista mea",
                        onClick = onMyList,
                        icon = if (saved) AppIcons.Check else AppIcons.Plus,
                        variant = SiteButtonVariant.Secondary,
                        modifier = Modifier.onFocusChanged { if (it.isFocused) onHeroFocus() },
                    )
                    SiteButton(
                        label = "Surprinde-mă",
                        onClick = { controller.turn(1) },
                        icon = AppIcons.Shuffle,
                        variant = SiteButtonVariant.Secondary,
                        modifier = Modifier
                            .focusRequester(surpriseFocus)
                            .onPreviewKeyEvent(nextCircle)
                            .onFocusChanged { if (it.isFocused) onHeroFocus() },
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "O poveste pregătită pentru următoarea ta pauză.",
                    style = siteBody(10, 16),
                    color = Ds.colors.muted,
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                // The three-card collage is now gradientslider's ring: the centre
                // card and its two peers are slots on a wrapping 3D track, and a
                // turn settles the poster the copy describes. The ring itself
                // takes no focus, so Right from the CTAs reaches the gold circle
                // instead of being swallowed by an endless row.
                HeroGradientCarousel(
                    shows = pool,
                    startIndex = startIndex,
                    controller = controller,
                    // Inset so the ring's off-stage cards never draw beside the
                    // copy column, and the three posters keep their air.
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 56.dp),
                    onActiveChange = onActiveShow,
                )

                SiteCard(
                    onClick = onPlay,
                    modifier = Modifier
                        // Clear of the ring's right-hand poster: the slots are
                        // taller than the collage's peers were.
                        .offset(x = 760.dp, y = 440.dp)
                        .size(120.dp)
                        .focusRequester(circleFocus)
                        .onPreviewKeyEvent(prevSurprise)
                        .onFocusChanged { if (it.isFocused) onHeroFocus() },
                    shape = RoundedCornerShape(59.dp),
                    background = Ds.colors.gold,
                    borderColor = Ds.colors.gold,
                    // The ring hugs the circle from outside, over the collage:
                    // the near-white ring reads against both the gold and the
                    // artwork, where ink disappeared.
                    focusColor = Ds.colors.focus,
                    focusedScale = 1.06f,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "ÎNCĂ UN",
                            style = siteBody(12, 16, FontWeight.Bold),
                            color = Ds.colors.ink,
                        )
                        Text(
                            text = "EPISOD.",
                            style = siteBody(12, 16, FontWeight.Bold),
                            color = Ds.colors.ink,
                        )
                        Text(
                            text = "✦",
                            style = siteBody(16, 20, FontWeight.Bold),
                            color = Ds.colors.ink,
                        )
                    }
                }

                Text(
                    text = "PERSONAJE MICI. POVEȘTI MARI.",
                    style = siteMono(18, tracking = 1.6f, weight = FontWeight.Medium),
                    color = Ds.colors.muted,
                    modifier = Modifier.offset(x = 369.dp, y = 532.dp),
                )
            }
        }
    }
}

/**
 * The billboard's card carousel swap.
 *
 * The poster ring carries the 3D turn; the copy block keeps a soft one-third
 * slide so the text swap lands with the ring rather than popping under it. The
 * travel is on the site's `--ease-out` curve and [DsMotion.NormalMs], the same
 * transform the card art hover already uses.
 *
 * Reduced motion keeps the turn and drops the travel: the new series is simply
 * there on the next frame.
 */
@Composable
private fun HeroCarouselSwap(
    frame: HomeHeroFrame,
    modifier: Modifier = Modifier,
    label: String = "hero-carousel-swap",
    content: @Composable (HomeHeroFrame) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedContent(
        targetState = frame,
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (slideInHorizontally(DsMotion.easeOut(DsMotion.NormalMs)) { it / 3 } +
                    fadeIn(DsMotion.easeOut(DsMotion.FastMs))) togetherWith
                    (slideOutHorizontally(DsMotion.easeOut(DsMotion.NormalMs)) { -it / 3 } +
                        fadeOut(DsMotion.easeOut(DsMotion.FastMs)))
            }
        },
        label = label,
        content = { turn -> content(turn) },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Channel worlds
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SiteChannelCard(
    channel: Channel,
    shows: List<Show>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = DsChannelTint.of(channel).accent
    SiteCard(
        onClick = onClick,
        modifier = modifier.height(250.dp),
        focusColor = Ds.colors.focus,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The "01" chip added nothing beside the 32 px channel name.
                Spacer(Modifier.weight(1f))
                Text(text = "↘", style = siteBody(24, 28), color = tint)
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = channel.displayLabel(),
                style = siteDisplay(32),
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = channel.tagline(),
                style = siteBody(13, 20),
                color = Ds.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.weight(1f))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = showCountLabel(shows.size),
                    style = siteBody(13, 18),
                    color = tint,
                )
                Spacer(Modifier.weight(1f))
                Box(modifier = Modifier.size(width = 88.dp, height = 54.dp)) {
                    shows.getOrNull(0)?.let { first ->
                        SiteArtwork(
                            showTitle = first.title,
                            imagePath = first.imagePath,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(width = 38.dp, height = 54.dp),
                            shape = RoundedCornerShape(6.dp),
                            rotation = -4f,
                        )
                    }
                    shows.getOrNull(1)?.let { second ->
                        SiteArtwork(
                            showTitle = second.title,
                            imagePath = second.imagePath,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = 25.dp)
                                .size(width = 38.dp, height = 54.dp),
                            shape = RoundedCornerShape(6.dp),
                            rotation = 2f,
                        )
                    }
                    shows.getOrNull(2)?.let { third ->
                        SiteArtwork(
                            showTitle = third.title,
                            imagePath = third.imagePath,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(width = 38.dp, height = 54.dp),
                            shape = RoundedCornerShape(6.dp),
                            rotation = 5f,
                        )
                    }
                }
            }
        }
    }
}
