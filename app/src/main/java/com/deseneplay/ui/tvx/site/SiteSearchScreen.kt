package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.viewmodel.CatalogViewModel

/** Standard QWERTY rows, with a number row above and diacritics below. */
private val siteSearchNumberRow = "1234567890"
private val siteSearchKeyRows = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")
private val siteSearchDiacritics = listOf("Ă", "Â", "Î", "Ș", "Ț")

private val SiteSearchKeyWidth = 96.dp
private val SiteSearchRowWidth = 1032.dp

/**
 * TV Search — no exported frame exists, so it is composed from the site kit.
 *
 * The keyboard is the primary interaction: a number row, QWERTY letters and
 * Romanian diacritics, all with the same focus ring. Results sit directly under
 * the keyboard as a horizontal card row; an empty result still offers clear and
 * catalog actions. Every card opens the real show detail route.
 */
@Composable
fun SiteSearchScreen(
    navController: NavHostController,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val results by viewModel.shows.collectAsStateWithLifecycle()
    val viewState = SiteSearchViewState(query = query, resultCount = results.size)
    val canClearQuery = SiteSearchAction.ClearQuery in viewState.actions

    val firstKey = remember { FocusRequester() }
    TvxEntryFocus(firstKey, key = "site-search-entry")

    fun append(char: String) {
        viewModel.setSearchQuery(query + char)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 12.dp, bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "CE VREI SĂ VEZI?",
                    style = siteDisplay(46, tracking = 1f),
                    color = Ds.colors.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${results.size} titluri",
                    style = siteMono(11, tracking = 1.2f),
                    color = Ds.colors.cyan,
                )
            }

            Spacer(Modifier.height(10.dp))

            // The field is a real focus target: UP from the keyboard lands here,
            // and activating it hands focus back to the first letter.
            SiteCard(
                onClick = { runCatching { firstKey.requestFocus() } },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                shape = RoundedCornerShape(18.dp),
                background = Ds.colors.glass,
                borderColor = Color.Transparent,
                focusColor = Ds.colors.focus,
                focusedScale = 1.01f,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = query.ifBlank { "Începe să tastezi…" },
                        style = siteBody(21, 28),
                        color = if (query.isBlank()) Ds.colors.muted else Ds.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    siteSearchNumberRow.forEach { key ->
                        SearchKey(
                            label = key.toString(),
                            onClick = { append(key.toString()) },
                            height = 56.dp,
                            fontSize = 22,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))

                siteSearchKeyRows.forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { index, key ->
                            SearchKey(
                                label = key.toString(),
                                onClick = { append(key.toString()) },
                                focusRequester = if (rowIndex == 0 && index == 0) firstKey else null,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    siteSearchDiacritics.forEach { key ->
                        SearchKey(
                            label = key,
                            onClick = { append(key) },
                            height = 56.dp,
                            fontSize = 22,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.width(SiteSearchRowWidth),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SiteCard(
                        onClick = { append(" ") },
                        modifier = Modifier.weight(5f).height(56.dp),
                        shape = RoundedCornerShape(10.dp),
                        background = Ds.colors.surface,
                        borderColor = Ds.colors.glassLine,
                        focusColor = Ds.colors.focus,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SpaceBar,
                                contentDescription = null,
                                tint = Ds.colors.text,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Spațiu", style = siteBody(14, 18), color = Ds.colors.text)
                        }
                    }
                    SiteCard(
                        onClick = { viewModel.setSearchQuery(query.dropLast(1)) },
                        modifier = Modifier.weight(2f).height(56.dp),
                        shape = RoundedCornerShape(10.dp),
                        background = Ds.colors.surface,
                        borderColor = Ds.colors.glassLine,
                        focusColor = Ds.colors.focus,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = null,
                                tint = Ds.colors.text,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Șterge", style = siteBody(14, 18), color = Ds.colors.text)
                        }
                    }
                    SiteCard(
                        onClick = { viewModel.setSearchQuery("") },
                        modifier = Modifier.weight(2f).height(56.dp),
                        shape = RoundedCornerShape(10.dp),
                        background = Ds.colors.surface,
                        borderColor = Ds.colors.glassLine,
                        focusColor = Ds.colors.focus,
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Golește", style = siteBody(14, 18), color = Ds.colors.text)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (viewState.isEmpty) {
                SiteStatePanel(
                    kicker = "NICIUN REZULTAT",
                    title = "Nu am găsit acel desen",
                    message = if (query.isBlank()) {
                        "Catalogul nu are titluri de afișat acum. Deschide catalogul complet sau încearcă din nou."
                    } else {
                        "Încearcă alt titlu, alt personaj sau alt canal. Poți șterge căutarea și porni din tot catalogul."
                    },
                    primaryLabel = if (canClearQuery) {
                        "Șterge căutarea"
                    } else {
                        "Vezi catalogul"
                    },
                    onPrimary = {
                        if (canClearQuery) {
                            viewModel.setSearchQuery("")
                            // The button disappears with the panel; return
                            // focus to the keyboard instead of dropping it.
                            runCatching { firstKey.requestFocus() }
                        } else {
                            navController.navigateSiteRoute(Screen.Catalog.route)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    secondaryLabel = if (canClearQuery) {
                        "Vezi catalogul"
                    } else {
                        null
                    },
                    onSecondary = if (canClearQuery) {
                        { navController.navigateSiteRoute(Screen.Catalog.route) }
                    } else {
                        null
                    },
                )
            } else {
                LazyRow(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(end = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(results, key = { show -> show.id }) { show ->
                        SiteScreenPoster(
                            show = show,
                            onClick = {
                                navController.navigate(Screen.ShowDetail(show.slug).route)
                            },
                            modifier = Modifier.width(156.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchKey(
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    height: Dp = 56.dp,
    fontSize: Int = 22,
) {
    SiteCard(
        onClick = onClick,
        modifier = Modifier.width(SiteSearchKeyWidth).height(height),
        shape = RoundedCornerShape(10.dp),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
        focusColor = Ds.colors.focus,
        focusedScale = 1.04f,
        focusRequester = focusRequester,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = siteBody(fontSize, fontSize + 4),
                color = Ds.colors.text,
            )
        }
    }
}
