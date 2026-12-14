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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.truncateAtWord
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.CatalogViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The frame's seven poster columns. */
private const val CatalogColumns = 7

/** LazyColumn items before the first poster row: title, filter bar, channel chips. */
private const val CatalogHeaderItems = 3

/**
 * TV Desene — `ui-rework/02 Desene.png`.
 *
 * Measured from the frame: the page sits on a 48 px margin, the heading is
 * ~70 px, the filter bar is 1167 px wide (not full width) and holds five
 * segments, and seven 9:16 posters fill the grid on a 24 px gutter. Selects are
 * cycle controls because a remote has no pointer.
 */
@Composable
fun SiteCatalogScreen(
    navController: NavHostController,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val shows by viewModel.shows.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val selectedAge by viewModel.selectedAgeRating.collectAsStateWithLifecycle()
    val selectedGenre by viewModel.selectedGenre.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    // Remembered: every recomposition used to rebuild the chip list and the
    // four labels, and the filter bar took a brand-new (unstable) instance.
    val filters = remember(selectedChannel, selectedGenre, selectedAge, selectedSort, genres) {
        SiteCatalogFilterState(
            selectedChannel = selectedChannel,
            selectedGenre = selectedGenre,
            selectedAge = selectedAge,
            selectedSort = selectedSort,
            genres = genres,
        )
    }
    val state = SiteCatalogViewState(
        filters = filters,
        isLoading = isLoading,
        resultCount = shows.size,
    )

    val entryFocus = remember { FocusRequester() }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val gridFocus = remember(shows.size) { List(shows.size) { FocusRequester() } }
    val showRows = remember(shows) { shows.chunked(CatalogColumns) }

    /**
     * Moves the ring by whole rows.
     *
     * Compose's nearest-node search only sees the current composition, so DOWN
     * from the last visible row had no card below it and fell back to another
     * card in the same row. Moving by index focuses the exact card.
     *
     * The scroll follows Colecții: the ring leads and the list travels only as
     * far as the card needs. A row already on screen is left to Compose's own
     * focus follow-scroll, the same nudge a collection rail gets, so walking the
     * grid no longer snaps a whole row to the top of the viewport. Only a row
     * that has no place on screen yet is brought in, and it comes in with the
     * shell's animated scroll rather than a cut.
     *
     * That order still holds for the prefetched row: it answers a focus request
     * while it has no layout position, so requesting focus first would leave the
     * ring off-screen with the list not scrolled at all.
     */
    fun moveByRow(from: Int, delta: Int): Boolean {
        val target = from + delta
        if (target < 0) return false
        if (target >= gridFocus.size) return true
        val requester = gridFocus[target]
        val rowItem = target / CatalogColumns + CatalogHeaderItems
        scope.launch {
            val onScreen = listState.layoutInfo.visibleItemsInfo.any { it.index == rowItem }
            if (!onScreen) {
                listState.animateScrollToItem(rowItem)
                // Wait for the travel to settle: focusing mid-animation would let
                // the ring's own follow-scroll fight the animation for the viewport.
                snapshotFlow {
                    !listState.isScrollInProgress &&
                        listState.layoutInfo.visibleItemsInfo.any { it.index == rowItem }
                }.first { it }
            }
            repeat(3) {
                if (runCatching { requester.requestFocus() }.isSuccess) return@launch
                withFrameNanos { }
            }
        }
        return true
    }

    // Entry focus for the first poster is requested here, from the same
    // requester the grid navigation uses, and only until it has succeeded: a
    // later filter change must not pull the ring out of the filter row.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    var entryRequested by remember { mutableStateOf(false) }
    LaunchedEffect(entryRequested, windowFocused, gridFocus.size, state.entryFocusTarget) {
        if (entryRequested || !windowFocused) return@LaunchedEffect
        if (state.entryFocusTarget != SiteCatalogFocusTarget.FirstPoster) return@LaunchedEffect
        if (gridFocus.isEmpty()) return@LaunchedEffect
        withFrameNanos { }
        entryRequested = runCatching { gridFocus.first().requestFocus() }.isSuccess
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 38.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(
                        text = "UN UNIVERS DE POVEȘTI",
                        style = siteMono(11, tracking = 2f),
                        color = Ds.colors.muted,
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "DESENE ANIMATE",
                        style = siteDisplay(70, tracking = 4f),
                        color = Ds.colors.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Alege povestea în care vrei să te întorci.",
                        style = siteBody(16, 22),
                        color = Ds.colors.muted,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Ds.colors.glass)
                        .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CyclePill(
                        label = filters.channelLabel,
                        onCycle = { viewModel.setChannel(filters.nextChannel()) },
                        modifier = Modifier.weight(1f),
                    )
                    CyclePill(
                        label = filters.genreLabel,
                        onCycle = { viewModel.setGenre(filters.nextGenre()) },
                        modifier = Modifier.weight(1f),
                    )
                    CyclePill(
                        label = filters.ageLabel,
                        onCycle = { viewModel.setAgeRating(filters.nextAge()) },
                        modifier = Modifier.weight(1f),
                    )
                    CyclePill(
                        label = filters.sortLabel,
                        onCycle = { viewModel.setSort(filters.nextSort()) },
                        modifier = Modifier.weight(1f),
                    )
                    CyclePill(
                        label = "Caută",
                        onCycle = { navController.navigate(Screen.Search.route) },
                        modifier = Modifier.width(150.dp),
                        caret = false,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    filters.channelChips.forEach { chip ->
                        val channel = chip.channel
                        val accent = DsChannelTint.of(channel).accent
                        val active = chip.selected
                        SiteCard(
                            onClick = {
                                viewModel.setChannel(if (active) null else channel.name)
                            },
                            shape = RoundedCornerShape(7.dp),
                            background = Color.Transparent,
                            borderColor = if (active) accent else Ds.colors.line,
                            focusColor = Ds.colors.focus,
                        ) {
                            Text(
                                text = "Desene ${channel.displayLabel()}",
                                style = siteBody(15, 20),
                                color = if (active) accent else Ds.colors.muted,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${shows.size} DE TITLURI",
                        style = siteMono(14, tracking = 1.8f),
                        color = Ds.colors.muted,
                    )
                }
            }

            if (shows.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(400.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            // A loading page still needs one real, focused route:
                            // the remote must not sit on a spinner with no target.
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                TvxLoading("Se aduce catalogul…")
                                Spacer(Modifier.height(16.dp))
                                SiteButton(
                                    label = "Vezi canalele",
                                    onClick = { navController.navigateSiteRoute(Screen.Channels.route) },
                                    focusRequester = if (
                                        state.entryFocusTarget == SiteCatalogFocusTarget.LoadingEscape
                                    ) {
                                        entryFocus
                                    } else {
                                        null
                                    },
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "NICIUN DESEN PENTRU FILTRELE ALESE",
                                    style = siteMono(12, tracking = 1.6f),
                                    color = Ds.colors.muted,
                                )
                                Spacer(Modifier.height(16.dp))
                                SiteButton(
                                    label = "Reîncarcă din arhivă",
                                    onClick = viewModel::refresh,
                                    focusRequester = if (
                                        state.entryFocusTarget == SiteCatalogFocusTarget.EmptyReload
                                    ) {
                                        entryFocus
                                    } else {
                                        null
                                    },
                                )
                                if (state.showsResetFilters) {
                                    Spacer(Modifier.height(10.dp))
                                    SiteButton(
                                        label = "Resetează filtrele",
                                        onClick = viewModel::clearFilters,
                                        variant = SiteButtonVariant.Secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    showRows,
                    key = { _, row -> "row-${row.first().id}" },
                ) { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        row.forEachIndexed { offset, show ->
                            val flatIndex = rowIndex * CatalogColumns + offset
                            SitePosterCard(
                                show = show,
                                saved = show.id in favoriteIds,
                                onClick = {
                                    navController.navigate(Screen.ShowDetail(show.slug).route)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(gridFocus[flatIndex])
                                    .verticalGridKeys(flatIndex, ::moveByRow),
                            )
                        }
                        repeat(CatalogColumns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** One catalog poster: artwork, title, `year · CHANNEL`, and save state. */
@Composable
private fun SitePosterCard(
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
                    .aspectRatio(9f / 16f)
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
                style = siteBody(20, 25, FontWeight.Bold),
                color = Ds.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${show.year} · ${show.channel.displayLabel().uppercase()}"
                        .truncateAtWord(CardMetaChars),
                    style = siteMono(12, tracking = 0.6f),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.dp, if (saved) Ds.colors.cyan else Ds.colors.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (saved) AppIcons.Check else AppIcons.Plus,
                        contentDescription = null,
                        tint = if (saved) Ds.colors.cyan else Ds.colors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Row-wise D-pad movement for the poster grid.
 *
 * Only intercepts Up/Down; Left/Right stay with Compose's own search, which
 * works inside a row.
 */
private fun Modifier.verticalGridKeys(
    index: Int,
    moveByRow: (from: Int, delta: Int) -> Boolean,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionDown -> moveByRow(index, CatalogColumns)
        Key.DirectionUp -> moveByRow(index, -CatalogColumns)
        else -> false
    }
}

/** A select that advances one press at a time. */
@Composable
private fun CyclePill(
    label: String,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier,
    caret: Boolean = true,
) {
    SiteCard(
        onClick = onCycle,
        modifier = modifier,
        shape = RoundedCornerShape(7.dp),
        background = Color.Transparent,
        borderColor = Color.Transparent,
        focusColor = Ds.colors.focus,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = label,
                style = siteBody(15, 18),
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (caret) {
                Text(text = "⌄", style = siteBody(14, 14), color = Ds.colors.muted)
            }
        }
    }
}
