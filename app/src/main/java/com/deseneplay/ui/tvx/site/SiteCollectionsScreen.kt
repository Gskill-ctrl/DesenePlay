package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.deseneplay.ui.viewmodel.CollectionsViewModel

private val siteCollectionLabels = mapOf(
    "newly-added" to "Cele mai noi",
    "pre-1990" to "Înainte de 1990",
    "1990s" to "Anii '90",
    "2000s" to "Anii 2000",
    "ages-3+" to "Pentru cei mici",
    "short-episodes" to "Episoade scurte",
)

/**
 * TV Colecții — site shell around the live editorial buckets.
 *
 * Rails are real poster links. Loading and empty both expose a working way out;
 * an empty bucket set gets retry and catalog actions instead of a blank page.
 */
@Composable
fun SiteCollectionsScreen(
    navController: NavHostController,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val visible = remember(collections) { collections.filterValues { it.isNotEmpty() } }
    val viewState = remember(isLoading, visible.size) {
        SiteCollectionViewState(
            isLoading = isLoading,
            hasContent = visible.isNotEmpty(),
        )
    }

    val entryFocus = remember { FocusRequester() }
    TvxEntryFocus(entryFocus, key = viewState.phase)

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 38.dp),
        ) {
            SitePageIntro(
                kicker = "${visible.size} COLECȚII EDITORIALE",
                title = "COLECȚII",
                subtitle = "Serii alese după deceniu, vârstă și durată, ca să găsești repede următoarea poveste.",
                trailing = {
                    if (viewState.phase == SiteCollectionPhase.Content) {
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = { navController.navigateSiteRoute(Screen.Catalog.route) },
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                },
            )
            Spacer(Modifier.height(24.dp))

            when (viewState.phase) {
                SiteCollectionPhase.Loading -> SiteStatePanel(
                    kicker = "SE PREGĂTESC COLECȚIILE",
                    title = "Punem poveștile pe rafturi",
                    message = "Catalogul se citește, apoi fiecare colecție apare cu posterele ei reale.",
                    primaryLabel = "Vezi catalogul",
                    onPrimary = { navController.navigateSiteRoute(Screen.Catalog.route) },
                    modifier = Modifier.weight(1f),
                    primaryFocus = entryFocus,
                )

                SiteCollectionPhase.Empty -> SiteStatePanel(
                    kicker = "NICIO COLECȚIE ÎNCĂ",
                    title = "Rafturile sunt goale",
                    message = "Colecțiile apar după ce catalogul este disponibil. Reîncearcă sau deschide catalogul complet.",
                    primaryLabel = "Reîncarcă",
                    onPrimary = viewModel::retry,
                    modifier = Modifier.weight(1f),
                    primaryFocus = entryFocus,
                    secondaryLabel = "Vezi catalogul",
                    onSecondary = { navController.navigateSiteRoute(Screen.Catalog.route) },
                )

                SiteCollectionPhase.Content -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    visible.entries.forEachIndexed { collectionIndex, entry ->
                        item(key = entry.key) {
                            Column {
                                SiteSectionHeading(
                                    title = siteCollectionLabels[entry.key] ?: entry.key,
                                    trailing = "${entry.value.size} titluri",
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                    contentPadding = PaddingValues(end = 4.dp),
                                ) {
                                    itemsIndexed(
                                        entry.value,
                                        key = { _, show -> show.id },
                                    ) { index, show ->
                                        SiteScreenPoster(
                                            show = show,
                                            onClick = {
                                                navController.navigate(Screen.ShowDetail(show.slug).route)
                                            },
                                            modifier = Modifier.width(194.dp),
                                            focusRequester = if (
                                                collectionIndex == 0 && index == 0
                                            ) {
                                                entryFocus
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
