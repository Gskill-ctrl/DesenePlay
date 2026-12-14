package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.ProgramRepository.ProgramUiState
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramTarget
import com.deseneplay.domain.models.targetAt
import com.deseneplay.ui.components.CatalogShimmer
import com.deseneplay.ui.components.DesenePlayTopBar
import com.deseneplay.ui.components.EmptyCatalogState
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.components.PhonePosterCard
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.navigation.toRoute
import com.deseneplay.ui.viewmodel.ProgramViewModel
import kotlinx.coroutines.delay

/**
 * Channel page — one channel world: its tint carried by the kicker and the
 * rule under the head, then the channel's poster wall.
 *
 * When the channel is broadcasting something playable right now, the page also
 * carries the site's "Intră în emisie" entry: it uses the same
 * [targetAt] decision as the Grila, so a tap lands on the episode that is on
 * air, at the broadcast minute, with the channel context.
 */
@Composable
fun ChannelScreen(
    channel: String,
    navController: androidx.navigation.NavHostController,
    catalogRepository: CatalogRepository,
    programViewModel: ProgramViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val parsedChannel = Channel.values().firstOrNull {
        it.name.equals(channel.replace("-", "").replace(" ", ""), ignoreCase = true)
    } ?: Channel.Unknown

    // The channel wall reads the same in-memory catalog Home draws, not the
    // show table: a channel that is on Home always has its wall here.
    val catalog by catalogRepository.getCatalog()
        .collectAsStateWithLifecycle(initialValue = null)
    val shows = remember(catalog, parsedChannel) {
        catalog?.shows.orEmpty().filter { it.published && it.channel == parsedChannel }
    }
    // The catalog flow starts empty and fills once the cache or the page lands,
    // so an empty catalog means "still loading", not "this channel is empty".
    val catalogLoaded = catalog?.shows?.isNotEmpty() == true

    // Same clock treatment as the Grila: the guide holds absolute windows, so
    // "now" is derived locally and the live entry appears/disappears with it.
    val programState by programViewModel.state.collectAsStateWithLifecycle()
    val nowEpochSec by produceState(initialValue = System.currentTimeMillis() / 1000) {
        while (true) {
            value = System.currentTimeMillis() / 1000
            delay(30_000L)
        }
    }
    val liveSlot = remember(programState, parsedChannel, nowEpochSec) {
        val schedule = (programState as? ProgramUiState.Ready)?.schedule ?: return@remember null
        schedule.grid[parsedChannel].orEmpty()
            .firstOrNull { nowEpochSec in it.startEpochSec..it.endEpochSec }
            ?: schedule.live[parsedChannel]?.now
                ?.takeIf { nowEpochSec in it.startEpochSec..it.endEpochSec }
    }
    // The slot on air, paired with its resolved target so the panel only draws
    // when the shared helper says there is a playable live feed to join.
    val liveEntry = liveSlot?.let { slot ->
        (slot.targetAt(nowEpochSec) as? ProgramTarget.Live)?.let { target -> slot to target }
    }

    val displayName = when (parsedChannel) {
        Channel.Unknown -> channel
        else -> parsedChannel.displayLabel()
    }
    val tint = DsChannelTint.of(parsedChannel).accent

    Column(modifier = modifier.fillMaxSize()) {
        DesenePlayTopBar(onBack = { navController.popBackStack() })

        PhonePageIntro(
            kicker = "Canal",
            title = displayName,
            subtitle = if (!catalogLoaded) {
                "Se aduce canalul…"
            } else {
                "${shows.size} titluri în catalog."
            },
            modifier = Modifier.padding(
                start = PhoneMetrics.Gutter,
                end = PhoneMetrics.Gutter,
                top = 14.dp,
            ),
        )

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .padding(horizontal = PhoneMetrics.Gutter)
                .fillMaxWidth()
                .height(1.dp)
                .background(tint.copy(alpha = 0.55f)),
        )

        Spacer(Modifier.height(14.dp))

        liveEntry?.let { (slot, target) ->
            PhonePanel(
                modifier = Modifier
                    .padding(horizontal = PhoneMetrics.Gutter)
                    .fillMaxWidth(),
                background = Ds.colors.surface,
                borderColor = tint.copy(alpha = 0.35f),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PhoneKicker(text = "Acum pe $displayName", color = tint)
                    Text(
                        text = slot.showTitle,
                        style = Ds.type.titleMd,
                        color = Ds.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PhoneCta(
                        label = "Intră în emisie",
                        icon = AppIcons.Play,
                        onClick = { navController.navigate(target.toRoute().route) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (!catalogLoaded) {
            CatalogShimmer()
        } else if (shows.isEmpty()) {
            EmptyCatalogState { navController.popBackStack() }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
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
}
