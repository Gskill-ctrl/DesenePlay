package com.deseneplay.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.ui.components.CatalogShimmer
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.CollectionsViewModel

/**
 * Collections — curated shelves (decades, ages, length) under one page head and
 * the site's shelf rhythm: kicker, Bebas title, poster rail.
 */
@Composable
fun CollectionsScreen(
    navController: NavHostController,
    viewModel: CollectionsViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    // CatalogShimmer is a LazyVerticalGrid; it cannot live inside verticalScroll.
    if (isLoading && collections.isEmpty()) {
        CatalogShimmer()
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        PhonePageIntro(
            kicker = "Biblioteca",
            title = "Colecții",
            subtitle = "Titluri aranjate pe decenii, vârste și durată.",
            modifier = Modifier.padding(
                start = PhoneMetrics.Gutter,
                end = PhoneMetrics.Gutter,
                top = 14.dp,
            ),
        )

        collections.entries.forEach { (key, shows) ->
            if (shows.isEmpty()) return@forEach

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PhoneSectionHeading(
                    title = collectionTitle(key),
                    kicker = "${shows.size} TITLURI",
                    modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(shows, key = { "${key}-${it.id}" }) { show ->
                        PhonePosterCard(
                            show = show,
                            onClick = {
                                navController.navigate(Screen.ShowDetail(show.slug).route)
                            },
                            modifier = Modifier.width(138.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

private fun collectionTitle(key: String): String = when (key) {
    "newly-added" -> "Adăugate recent"
    "pre-1990" -> "Înainte de 1990"
    "1990s" -> "Anii 1990"
    "2000s" -> "Anii 2000"
    "ages-3+" -> "Pentru cei mici"
    "short-episodes" -> "Episoade scurte"
    else -> key.replace("-", " ").replaceFirstChar { it.uppercase() }
}
