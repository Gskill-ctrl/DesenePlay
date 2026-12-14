package com.deseneplay.ui.tvx.site

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.seasonCountLabel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.ShowDetailViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * LazyColumn items above the episode grid: breadcrumb, show card, heading and
 * the season/status toolbar. The grid's first row is [DetailFirstGridItem].
 */
private const val DetailHeroItem = 1
private const val DetailToolbarItem = 3
private const val DetailFirstGridItem = 4

/** Tiles per episode row. */
private const val DetailColumns = 4

/** Gap kept between a row brought in by a focus move and the frame edge. */
private val DetailTravelInset = 16.dp

/**
 * TV Detaliu — `ui-rework/03 Detaliu.png`.
 *
 * The breadcrumb, the hero card with its fact pills and three actions, the
 * "Fișa poveștii" panel beside it, and the episode grid with a season/status
 * toolbar. The frame's example slug is replaced by the real route argument, so
 * every card can open its own show and episode.
 */
@Composable
fun SiteDetailScreen(
    slug: String,
    navController: NavHostController,
    viewModel: ShowDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(slug) { viewModel.loadShow(slug) }

    val show by viewModel.show.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val entryFocus = remember { FocusRequester() }

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        val s = show
        if (s == null) {
            val notFoundFocus = remember { FocusRequester() }
            TvxEntryFocus(notFoundFocus, show == null)
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvxLoading("Se aduce serialul…")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = { navController.navigateSiteRoute(Screen.Catalog.route) },
                            focusRequester = notFoundFocus,
                        )
                        SiteButton(
                            label = "Reîncarcă",
                            onClick = { viewModel.loadShow(slug) },
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }
            }
        } else {

        val episodes = s.episodes
        val seasons = remember(s) { episodes.map { it.season }.distinct().sorted() }
        val watched = episodes.count { it.completed }
        val progress = if (episodes.isEmpty()) 0f else watched.toFloat() / episodes.size

        var seasonFilter by rememberSaveable(s.id) { mutableStateOf(0) }
        var statusFilter by rememberSaveable(s.id) { mutableStateOf(0) }
        val filtered = remember(episodes, seasonFilter, statusFilter) {
            episodes
                .filter { seasonFilter == 0 || it.season == seasonFilter }
                .filter {
                    when (statusFilter) {
                        1 -> !it.completed
                        2 -> it.completed
                        else -> true
                    }
                }
                .sortedWith(compareBy({ it.season }, { it.number }))
        }
        val episodeRows = remember(filtered) { filtered.chunked(DetailColumns) }
        // A movie/series with no published stream still has to lead somewhere:
        // Watch resolves the source and shows its own retry state. Gating the
        // whole detail page on a cached URL made every episode card dead.
        val resume = remember(episodes) {
            episodes.firstOrNull { !it.completed } ?: episodes.firstOrNull()
        }

        TvxEntryFocus(entryFocus, s.id)

        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val travelInset = with(LocalDensity.current) { DetailTravelInset.roundToPx() }
        val travelMs = if (LocalReducedMotion.current) 0 else DsMotion.QuickMs
        val tileFocus = remember(filtered) { List(filtered.size) { FocusRequester() } }
        val toolbarFocus = remember { List(3) { FocusRequester() } }

        /** The lazy item that owns a flat tile index. */
        fun rowItemOf(tile: Int) = DetailFirstGridItem + tile / DetailColumns

        /**
         * Puts [item] inside the viewport with a travel, then hands the ring to
         * [requester].
         *
         * Compose answers a focus request that lands off the viewport by jumping
         * the list straight to the target, so every step on this page read as the
         * content being replaced instead of moved. Like the catalog grid, the move
         * is made here first and the ring follows once the list settles: a request
         * mid-travel would be answered by another jump and cut the animation
         * short. A row already inside the viewport is not scrolled at all, so a
         * step between two visible rows is only the ring moving.
         */
        fun travelTo(item: Int, requester: FocusRequester) {
            scope.launch {
                val info = listState.layoutInfo
                val row = info.visibleItemsInfo.firstOrNull { it.index == item }
                if (row == null) {
                    listState.animateScrollToItem(item)
                } else {
                    // Keep the travel as short as the row allows: down travels
                    // until the row clears the bottom edge, up until it clears
                    // the top one, and a row already clear of both stays put.
                    // The content padding is not glass, so the edges are the
                    // viewport less that padding, not the raw viewport bounds.
                    val visibleTop = info.viewportStartOffset + info.beforeContentPadding
                    val visibleBottom = info.viewportEndOffset - info.afterContentPadding
                    val lowest = visibleBottom - travelInset - row.size
                    val highest = visibleTop + travelInset
                    val target = row.offset.coerceIn(highest, maxOf(highest, lowest))
                    if (target != row.offset) {
                        listState.travelBy((row.offset - target).toFloat(), travelMs)
                    }
                }
                snapshotFlow {
                    !listState.isScrollInProgress &&
                        listState.layoutInfo.visibleItemsInfo.any { it.index == item }
                }.first { it }
                repeat(3) {
                    if (runCatching { requester.requestFocus() }.isSuccess) return@launch
                    withFrameNanos { }
                }
            }
        }

        /**
         * Up/Down inside the grid: the row above or below, same column.
         *
         * Up from the first row lands on the toolbar control standing over that
         * column — the search field spans the first two columns, then the season
         * and status selects — which is where focus search put the ring before,
         * now travelled to instead of jumped to.
         */
        fun moveInGrid(from: Int, delta: Int): Boolean {
            val row = from / DetailColumns
            val column = from % DetailColumns
            val nextRow = row + delta
            if (delta > 0) {
                // Under the last row there is nothing: swallowing the press keeps
                // focus search from picking a card in another column instead.
                if (nextRow * DetailColumns >= filtered.size) return true
                val next = (nextRow * DetailColumns + column).coerceAtMost(filtered.size - 1)
                travelTo(rowItemOf(next), tileFocus[next])
                return true
            }
            if (nextRow >= 0) {
                val above = (nextRow * DetailColumns + column).coerceAtMost(filtered.size - 1)
                travelTo(rowItemOf(above), tileFocus[above])
                return true
            }
            val card = when (column) {
                0, 1 -> 0
                2 -> 1
                else -> 2
            }
            travelTo(DetailToolbarItem, toolbarFocus[card])
            return true
        }

        /** Down from the toolbar enters the grid; Up returns to the show card. */
        fun moveFromToolbar(card: Int, delta: Int): Boolean {
            if (delta < 0) {
                travelTo(DetailHeroItem, entryFocus)
                return true
            }
            if (filtered.isEmpty()) return false
            val column = when (card) {
                0 -> 0
                1 -> 2
                else -> 3
            }
            val tile = column.coerceAtMost(filtered.size - 1)
            travelTo(rowItemOf(tile), tileFocus[tile])
            return true
        }

        // Down off the hero's actions reaches the toolbar through the same
        // travel, so leaving the show card does not snap the list either.
        val enterEpisodes: () -> Boolean = {
            if (filtered.isEmpty()) {
                false
            } else {
                travelTo(DetailToolbarItem, toolbarFocus[0])
                true
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 48.dp, end = 84.dp, top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BreadcrumbLink("Acasă") { navController.navigateSiteRoute(Screen.Home.route) }
                    Text(text = "›", style = siteBody(13, 18), color = Ds.colors.muted)
                    BreadcrumbLink("Desene animate") {
                        navController.navigateSiteRoute(Screen.Catalog.route)
                    }
                    Text(text = "›", style = siteBody(13, 18), color = Ds.colors.muted)
                    Text(
                        text = s.title,
                        style = siteBody(13, 18),
                        color = Ds.colors.muted,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 24.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Ds.colors.surface)
                        .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(26.dp))
                        .padding(start = 28.dp, end = 12.dp, top = 0.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(44.dp),
                ) {
                    DetailHero(
                        show = s,
                        seasons = seasons.size,
                        watched = watched,
                        progress = progress,
                        isFavorite = isFavorite,
                        canPlay = resume != null,
                        entryFocus = entryFocus,
                        onPlay = {
                            resume?.let { ep ->
                                navController.navigate(
                                    Screen.Watch(s.id, ep.season, ep.number).route,
                                )
                            }
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDown = enterEpisodes,
                        modifier = Modifier.weight(1f),
                    )
                    DetailFactSheet(
                        show = s,
                        seasons = seasons.size,
                        modifier = Modifier.width(462.dp),
                    )
                }
            }

            item {
                Text(
                    text = "EPISOADE ${s.title.uppercase()}",
                    style = siteDisplay(34),
                    color = Ds.colors.text,
                )
            }

            if (episodes.isEmpty()) {
                item {
                    EpisodeEmpty {
                        navController.navigate(Screen.Channel(s.channel.name).route)
                    }
                }
            } else {
                item {
                    EpisodeToolbar(
                        seasons = seasons,
                        seasonFilter = seasonFilter,
                        onSeason = { seasonFilter = it },
                        statusFilter = statusFilter,
                        onStatus = { statusFilter = it },
                        onSearch = { navController.navigate(Screen.Search.route) },
                        focusRequesters = toolbarFocus,
                        onVertical = ::moveFromToolbar,
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "NICIUN EPISOD PENTRU FILTRELE ALESE",
                                style = siteMono(12, tracking = 1.6f),
                                color = Ds.colors.muted,
                            )
                            Spacer(Modifier.height(16.dp))
                            SiteButton(
                                label = "Resetează filtrele",
                                onClick = {
                                    seasonFilter = 0
                                    statusFilter = 0
                                },
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        episodeRows,
                        key = { _, row -> "ep-${row.first().id}" },
                    ) { rowIndex, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            row.forEachIndexed { offset, episode ->
                                val flat = rowIndex * DetailColumns + offset
                                SiteEpisodeTile(
                                    episode = episode,
                                    onClick = {
                                        navController.navigate(
                                            Screen.Watch(s.id, episode.season, episode.number).route,
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalKeys(flat, ::moveInGrid)
                                        // A modifier, not SiteCard's own focusRequester:
                                        // that parameter marks an entry-focus target
                                        // and every card carrying one claims the
                                        // ring when it composes, which pulled the
                                        // list down to a freshly built row.
                                        .focusRequester(tileFocus[flat]),
                                )
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Scrolls the list by [delta] px over [durationMs] instead of cutting there.
 *
 * A zero duration (reduced motion) leaves the list at the landed position, the
 * same frame a jump would have taken it there.
 */
private suspend fun LazyListState.travelBy(delta: Float, durationMs: Int) {
    if (delta == 0f) return
    scroll {
        var consumed = 0f
        animate(
            initialValue = 0f,
            targetValue = delta,
            animationSpec = tween(durationMillis = durationMs, easing = DsMotion.EaseOut),
        ) { value, _ ->
            // Only the step since the last frame reaches the list: it clamps at
            // its own ends, and the running total would re-send travelled px.
            scrollBy(value - consumed)
            consumed = value
        }
    }
}

/**
 * Up/Down for one focusable in a vertical stack: [onVertical] answers them and
 * names the slot it was pressed on. Left/Right stay with Compose's own search.
 */
private fun Modifier.verticalKeys(
    slot: Int,
    onVertical: (slot: Int, delta: Int) -> Boolean,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionDown -> onVertical(slot, 1)
        Key.DirectionUp -> onVertical(slot, -1)
        else -> false
    }
}

@Composable
private fun BreadcrumbLink(label: String, onClick: () -> Unit) {
    SiteCard(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        background = androidx.compose.ui.graphics.Color.Transparent,
        borderColor = androidx.compose.ui.graphics.Color.Transparent,
        focusColor = Ds.colors.focus,
    ) {
        // SiteCard keeps a 56 dp focus target, so the label is centred inside
        // it; left at the card's default top-left it sat above the row's
        // centred chevrons and title. The box wraps the label instead of
        // filling the card: `fillMaxSize` took the row's whole width, which
        // stretched this link across the breadcrumb and squeezed the chevrons
        // and the show title to nothing.
        Box(
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp),
        ) {
            Text(
                text = label,
                style = siteBody(13, 18),
                color = Ds.colors.muted,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Hero + facts
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DetailHero(
    show: Show,
    seasons: Int,
    watched: Int,
    progress: Float,
    isFavorite: Boolean,
    canPlay: Boolean,
    entryFocus: FocusRequester,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDown: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(show.id) { mutableStateOf(false) }
    val isLong = show.description.length > 210
    Column(modifier = modifier) {
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            SiteArtwork(
                showTitle = show.title,
                imagePath = show.imagePath,
                modifier = Modifier
                    .width(210.dp)
                    .aspectRatio(2f / 3f),
                shape = RoundedCornerShape(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "POVEȘTILE COPILĂRIEI, MAI APROAPE",
                    style = siteMono(10, tracking = 1.8f),
                    color = Ds.colors.cyan,
                )
                Text(
                    text = show.title,
                    style = siteDisplay(72),
                    color = Ds.colors.text,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SiteMetaPill(show.ageRating.label, tint = Ds.colors.green)
                    SiteMetaPill(show.year.toString())
                    SiteMetaPill("${show.episodeCount} episoade")
                    if (seasons > 0) SiteMetaPill(seasonCountLabel(seasons))
                    SiteMetaPill(
                        text = DsChannelTint.displayName(show.channel).uppercase(),
                        tint = DsChannelTint.of(show.channel).accent,
                    )
                }
                Text(
                    text = show.description,
                    style = siteBody(15, 24),
                    color = Ds.colors.muted,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isLong) {
                    SiteCard(
                        onClick = { expanded = !expanded },
                        shape = RoundedCornerShape(6.dp),
                        background = androidx.compose.ui.graphics.Color.Transparent,
                        borderColor = androidx.compose.ui.graphics.Color.Transparent,
                        focusColor = Ds.colors.focus,
                    ) {
                        Text(
                            text = if (expanded) "Arată mai puțin" else "Citește tot",
                            style = siteBody(13, 18, FontWeight.Bold),
                            color = Ds.colors.gold,
                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.onPreviewKeyEvent { event ->
                // Answered on the row so every action below the copy shares it.
                event.type == KeyEventType.KeyDown &&
                    event.key == Key.DirectionDown &&
                    onDown()
            },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // One save action. "Lista mea" and "Urmărește" were two
            // near-synonym verbs with different icons for the same intent, and
            // the viewer could not tell them apart without thinking about it.
            SiteButton(
                label = "Vizionează acum",
                onClick = onPlay,
                icon = AppIcons.Play,
                enabled = canPlay,
                focusRequester = if (canPlay) entryFocus else null,
            )
            SiteButton(
                label = if (isFavorite) "În listă" else "Lista mea",
                onClick = onToggleFavorite,
                icon = if (isFavorite) AppIcons.Check else AppIcons.Plus,
                variant = SiteButtonVariant.Secondary,
                focusRequester = if (canPlay) null else entryFocus,
            )
            if (!canPlay) {
                Text(
                    text = "Sursa video nu este încă disponibilă.",
                    style = siteBody(12, 18),
                    color = Ds.colors.gold,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .height(3.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Ds.colors.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(Ds.colors.cyan),
                )
            }
            Text(
                text = "$watched / ${show.episodes.size} EPISOADE VĂZUTE",
                style = siteMono(10, tracking = 0.8f),
                color = Ds.colors.muted,
            )
            Text(
                text = if (watched == 0) "Povestea ta începe cu primul episod." else "Continuă de unde ai rămas.",
                style = siteBody(11, 16),
                color = Ds.colors.muted,
            )
        }
    }
}

@Composable
private fun DetailFactSheet(
    show: Show,
    seasons: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Ds.colors.glass)
            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(20.dp))
            .padding(26.dp),
    ) {
        Text(
            text = "FIȘA POVEȘTII",
            style = siteMono(10, tracking = 2f),
            color = Ds.colors.muted,
        )
        Text(
            text = "DESPRE SERIAL",
            style = siteDisplay(32),
            color = Ds.colors.text,
        )
        Spacer(Modifier.height(10.dp))
        FactRow("Episoade", show.episodeCount.toString())
        FactDivider()
        FactRow("Sezoane", seasons.toString())
        FactDivider()
        FactRow("Gen", if (show.genre.isBlank()) "Animație" else show.genre)
        FactDivider()
        FactRow("Vârstă recomandată", show.ageRating.label)
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 19.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = siteBody(13, 20),
            color = Ds.colors.muted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = siteBody(13, 20),
            color = Ds.colors.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun FactDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Ds.colors.line),
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Episodes
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EpisodeToolbar(
    seasons: List<Int>,
    seasonFilter: Int,
    onSeason: (Int) -> Unit,
    statusFilter: Int,
    onStatus: (Int) -> Unit,
    onSearch: () -> Unit,
    focusRequesters: List<FocusRequester>,
    onVertical: (card: Int, delta: Int) -> Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Ds.colors.glass)
            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SiteCard(
            onClick = onSearch,
            modifier = Modifier
                .width(560.dp)
                .verticalKeys(0, onVertical)
                .focusRequester(focusRequesters[0]),
            shape = RoundedCornerShape(999.dp),
            background = Ds.colors.background.copy(alpha = 0.4f),
            borderColor = Ds.colors.line,
        ) {
            Text(
                text = "Caută un episod…  ⌕",
                style = siteBody(14, 18),
                color = Ds.colors.muted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
        Text(text = "Sezon", style = siteBody(12, 18), color = Ds.colors.muted)
        SiteCard(
            onClick = {
                val options = listOf(0) + seasons
                onSeason(options[(options.indexOf(seasonFilter) + 1) % options.size])
            },
            modifier = Modifier
                .verticalKeys(1, onVertical)
                .focusRequester(focusRequesters[1]),
            shape = RoundedCornerShape(7.dp),
            background = Ds.colors.glass,
            borderColor = Ds.colors.line,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (seasonFilter == 0) "Toate" else "Sezonul $seasonFilter",
                    style = siteBody(14, 18),
                    color = Ds.colors.text,
                )
                Text(text = "⌄", style = siteBody(14, 14), color = Ds.colors.muted)
            }
        }
        Text(text = "Stare", style = siteBody(12, 18), color = Ds.colors.muted)
        SiteCard(
            onClick = { onStatus((statusFilter + 1) % 3) },
            modifier = Modifier
                .verticalKeys(2, onVertical)
                .focusRequester(focusRequesters[2]),
            shape = RoundedCornerShape(7.dp),
            background = Ds.colors.glass,
            borderColor = Ds.colors.line,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when (statusFilter) {
                        1 -> "Nevăzute"
                        2 -> "Văzute"
                        else -> "Toate"
                    },
                    style = siteBody(14, 18),
                    color = Ds.colors.text,
                )
                Text(text = "⌄", style = siteBody(14, 14), color = Ds.colors.muted)
            }
        }
    }
}

@Composable
private fun SiteEpisodeTile(
    episode: Episode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The catalog ships every media_url empty and the player resolves it at play
    // time, so requiring a cached URL here labelled almost every episode
    // "Indisponibil temporar". `available` is the catalog's own answer.
    val available = episode.available
    SiteCard(
        onClick = onClick,
        modifier = modifier.height(150.dp),
        background = Ds.colors.surface,
        focusColor = Ds.colors.focus,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = episode.number.toString().padStart(2, '0'),
                style = siteDisplay(34),
                color = if (available) Ds.colors.cyan else Ds.colors.muted,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = episode.name,
                    style = siteBody(14, 20, FontWeight.Bold),
                    color = if (available) Ds.colors.text else Ds.colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Sezonul ${episode.season} · Episodul ${episode.number}",
                    style = siteMono(10, tracking = 0.6f),
                    color = Ds.colors.muted,
                )
                if (!available) {
                    Text(
                        text = "Indisponibil temporar",
                        style = siteBody(10, 14),
                        color = Ds.colors.gold,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (episode.completed) {
                            Ds.colors.green.copy(alpha = 0.12f)
                        } else {
                            Ds.colors.glass
                        },
                    )
                    .border(
                        1.dp,
                        if (episode.completed) Ds.colors.green.copy(alpha = 0.5f) else Ds.colors.line,
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (episode.completed) "Văzut" else "Nevăzut",
                    style = siteBody(10, 14),
                    color = if (episode.completed) Ds.colors.green else Ds.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun EpisodeEmpty(onChannel: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "EPISOADELE NU SUNT ÎNCĂ LISTATE",
            style = siteMono(12, tracking = 1.6f),
            color = Ds.colors.muted,
        )
        Text(
            text = "Catalogul nu are episoade pentru acest serial.",
            style = siteBody(14, 20),
            color = Ds.colors.muted,
        )
        SiteButton(label = "Vezi canalul", onClick = onChannel)
    }
}
