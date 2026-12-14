package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.ui.components.CatalogShimmer
import com.deseneplay.ui.components.EmptyCatalogState
import com.deseneplay.ui.components.PhoneChoiceChip
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.components.DsLoader
import com.deseneplay.ui.design.components.DsSearchField
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.CatalogViewModel

/**
 * Catalog ("Desene") — the browse page on the site's language: mono kicker,
 * Bebas page title, the glass search pill, outlined choice filters, the printed
 * result count and the 2:3 poster wall.
 */
@Composable
fun CatalogScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val shows by viewModel.shows.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val selectedAgeRating by viewModel.selectedAgeRating.collectAsStateWithLifecycle()
    val selectedGenre by viewModel.selectedGenre.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()

    // Search commits on submit (wireframe: explicit "Caută" button),
    // so the field keeps its own draft state.
    var draftQuery by remember { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery) { draftQuery = searchQuery }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val gridColumns = when {
        screenWidthDp < 600 -> GridCells.Fixed(2)
        screenWidthDp < 900 -> GridCells.Fixed(3)
        else -> GridCells.Fixed(4)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Page head ────────────────────────────────────────────────
            PhonePageIntro(
                kicker = "Un univers de povești",
                title = "Desene animate",
                subtitle = "Alege povestea în care vrei să te întorci.",
                modifier = Modifier.padding(
                    start = PhoneMetrics.Gutter,
                    end = PhoneMetrics.Gutter,
                    top = 14.dp,
                ),
            )

            Spacer(Modifier.height(14.dp))

            // ── Search + filters ─────────────────────────────────────────
            Column(
                modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DsSearchField(
                    value = draftQuery,
                    onValueChange = {
                        draftQuery = it
                        viewModel.setSearchQuery(it)
                    },
                    placeholder = "Caută un desen…",
                    modifier = Modifier.fillMaxWidth(),
                    leading = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Ds.colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                // The chip row scrolls, and used to clip its last chip mid-word
                // with nothing to say the row continues. A fade at the trailing
                // edge is the cue; it disappears once the row is fully seen.
                val chipScroll = rememberScrollState()
                Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(chipScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DropdownPill(
                        label = selectedChannel?.let { channelLabel(it) } ?: "Toate canalele",
                        options = listOf(null to "Toate canalele") +
                            Channel.entries.filter { it != Channel.Unknown }
                                .map { it.name to channelLabel(it.name) },
                        onPick = viewModel::setChannel,
                    )
                    DropdownPill(
                        label = selectedGenre ?: "Toate genurile",
                        options = listOf(null to "Toate genurile") + genres.map { it to it },
                        onPick = viewModel::setGenre,
                    )
                    DropdownPill(
                        label = selectedAgeRating ?: "Orice vârstă",
                        options = listOf(null to "Orice vârstă") +
                            AgeRating.entries.filter { it != AgeRating.Unknown }
                                .map { it.label to it.label },
                        onPick = viewModel::setAgeRating,
                    )
                    DropdownPill(
                        label = sortLabel(selectedSort),
                        options = listOf(
                            "newest" to "Recent adăugate",
                            "year" to "După an (vechi→noi)",
                            "alpha" to "Alfabetic",
                        ),
                        onPick = { it?.let(viewModel::setSort) },
                    )
                }
                    if (chipScroll.canScrollForward) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(32.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Ds.colors.background),
                                    ),
                                ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── Channel worlds as filter pills ───────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = PhoneMetrics.Gutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Channel.entries.filter { it != Channel.Unknown }.forEach { channel ->
                    PhoneChoiceChip(
                        label = channel.displayLabel(),
                        selected = selectedChannel == channel.name,
                        accent = DsChannelTint.of(channel).accent,
                        onClick = {
                            viewModel.setChannel(
                                if (selectedChannel == channel.name) null else channel.name,
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PhoneMetrics.Gutter, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PhoneKicker("${shows.size} titluri", color = Ds.colors.muted)
            }

            // ── Poster wall ──────────────────────────────────────────────
            if (isLoading && shows.isEmpty()) {
                CatalogShimmer()
            } else if (shows.isEmpty()) {
                EmptyCatalogState { viewModel.refresh() }
            } else {
                LazyVerticalGrid(
                    columns = gridColumns,
                    contentPadding = PaddingValues(
                        start = PhoneMetrics.Gutter,
                        end = PhoneMetrics.Gutter,
                        bottom = 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(shows, key = { it.id }) { show ->
                        PhonePosterCard(
                            show = show,
                            onClick = {
                                navController.navigate(Screen.ShowDetail(show.slug).route)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        if (isLoading && shows.isNotEmpty()) {
            DsLoader(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            )
        }
    }
}

private fun channelLabel(name: String): String =
    name.replace("CartoonNetwork", "Cartoon Network")

private fun sortLabel(sort: String): String = when (sort) {
    "newest" -> "Recent adăugate"
    "year" -> "După an"
    else -> "Alfabetic"
}

/**
 * Select pill: mono label + chevron, opening a small menu of options.
 * Null option value means "all" / cleared filter.
 */
@Composable
private fun DropdownPill(
    label: String,
    options: List<Pair<String?, String>>,
    onPick: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Box {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(Ds.colors.glass)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = label, style = Ds.type.meta, color = Ds.colors.text)
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = null,
                tint = Ds.colors.muted,
                modifier = Modifier.size(15.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, style = Ds.type.titleSm, color = Ds.colors.text) },
                    onClick = {
                        expanded = false
                        onPick(value)
                    },
                )
            }
        }
    }
}

