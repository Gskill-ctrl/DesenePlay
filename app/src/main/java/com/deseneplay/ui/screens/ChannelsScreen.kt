package com.deseneplay.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.ui.components.CatalogShimmer
import com.deseneplay.ui.components.EmptyCatalogState
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.orderedChannels
import com.deseneplay.ui.components.showCountLabel
import com.deseneplay.ui.components.tagline
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.viewmodel.HomeViewModel

/**
 * Phone Canale — the four channel worlds the app is organised around.
 *
 * The grouping is not written here: [orderedChannels] and [tagline] are the same
 * helpers the TV Canale screen and the Home channel cards use, so there is one
 * source of truth for what a Channel is and what it says. Opening one lands on
 * [ChannelScreen], which the phone shell already had.
 */
@Composable
fun ChannelsScreen(
    navController: NavHostController,
    viewModel: HomeViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val shows = remember(catalog) { catalog.shows.filter { it.published } }
    val channels = remember(shows) { orderedChannels(shows) }
    val loaded = shows.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        PhonePageIntro(
            title = "Canale",
            subtitle = "Cele patru lumi în care e împărțit catalogul.",
            modifier = Modifier.padding(
                start = PhoneMetrics.Gutter,
                end = PhoneMetrics.Gutter,
                top = 14.dp,
            ),
        )

        Spacer(Modifier.height(16.dp))

        when {
            !loaded -> CatalogShimmer()

            channels.isEmpty() -> EmptyCatalogState { navController.popBackStack() }

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = PhoneMetrics.Gutter,
                    end = PhoneMetrics.Gutter,
                    bottom = 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(channels, key = { it.name }) { channel ->
                    PhoneChannelCard(
                        channel = channel,
                        showCount = shows.count { it.channel == channel },
                        onClick = {
                            navController.navigate(Screen.Channel(channel.name).route)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneChannelCard(
    channel: com.deseneplay.domain.models.Channel,
    showCount: Int,
    onClick: () -> Unit,
) {
    val tint = DsChannelTint.of(channel).accent
    PhoneCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(PhoneMetrics.PanelRadius),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel.displayLabel(),
                    style = Ds.type.titleMd,
                    color = Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Text(text = "↘", style = Ds.type.titleSm, color = tint)
            }
            Text(
                text = channel.tagline(),
                style = Ds.type.meta,
                color = Ds.colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = showCountLabel(showCount),
                style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                color = tint,
                maxLines = 1,
            )
        }
    }
}
