package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.viewmodel.HomeViewModel
import com.deseneplay.ui.viewmodel.MyListViewModel

/**
 * TV Lista mea — no Figma frame; composed with the same header, poster cards
 * and focus language as the catalog.
 *
 * Every visible card is a real destination: continue cards open the player,
 * saved posters open show detail, and the empty state opens the catalog.
 */
@Composable
fun SiteLibraryScreen(
    navController: NavHostController,
    viewModel: MyListViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel(),
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val catalog by homeViewModel.catalog.collectAsStateWithLifecycle()

    val images = remember(catalog) { catalog.shows.associate { it.id to it.imagePath } }
    val titles = remember(catalog) { catalog.shows.associate { it.id to it.title } }
    val viewState = remember(continueWatching, favorites.size) {
        SiteLibraryViewState(
            hasContinueWatching = continueWatching.isNotEmpty(),
            savedCount = favorites.size,
        )
    }

    val entryFocus = remember { FocusRequester() }
    val entryKey = continueWatching.firstOrNull()?.id
        ?: favorites.firstOrNull()?.id
        ?: "empty-list"
    val favoriteRows = remember(favorites) { favorites.chunked(7) }
    TvxEntryFocus(entryFocus, entryKey)

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                // No kicker: "0 TITLURI SALVATE" above "LISTA MEA" said the
                // heading again. The count belongs to the SALVATE section, and
                // it is there.
                SitePageIntro(
                    title = "LISTA MEA",
                    subtitle = "Titlurile pe care le-ai păstrat și episoadele de reluat, într-un singur loc.",
                )
            }

            if (continueWatching.isNotEmpty()) {
                item {
                    SiteSectionHeading(
                        title = "CONTINUĂ VIZIONAREA",
                        trailing = "${continueWatching.size} episoade",
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        itemsIndexed(continueWatching, key = { _, episode -> episode.id }) { index, episode ->
                            SiteContinueCard(
                                title = titles[episode.showId] ?: "Episod",
                                episode = episode,
                                imagePath = images[episode.showId].orEmpty(),
                                onClick = {
                                    navController.navigate(
                                        Screen.Watch(episode.showId, episode.season, episode.number).route,
                                    )
                                },
                                modifier = Modifier.width(300.dp),
                                focusRequester = if (index == 0) entryFocus else null,
                            )
                        }
                    }
                }
            }

            item {
                SiteSectionHeading(
                    title = "SALVATE",
                    trailing = "${favorites.size} titluri",
                )
            }

            if (favorites.isEmpty()) {
                item {
                    // The condition is stated once, and the action is the one
                    // a viewer would take anyway.
                    SiteStatePanel(
                        title = "Nimic salvat încă",
                        primaryLabel = "Vezi catalogul",
                        onPrimary = { navController.navigateSiteRoute(Screen.Catalog.route) },
                        modifier = Modifier.fillMaxWidth().height(390.dp),
                        primaryFocus = if (viewState.isEmpty) entryFocus else null,
                    )
                }
            } else {
                items(favoriteRows, key = { row -> "saved-${row.first().id}" }) { row ->
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        row.forEach { show ->
                            SiteScreenPoster(
                                show = show,
                                onClick = {
                                    navController.navigate(Screen.ShowDetail(show.slug).route)
                                },
                                modifier = Modifier.weight(1f),
                                focusRequester = if (
                                    continueWatching.isEmpty() &&
                                    show == favorites.first()
                                ) {
                                    entryFocus
                                } else {
                                    null
                                },
                            )
                        }
                        repeat(7 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
