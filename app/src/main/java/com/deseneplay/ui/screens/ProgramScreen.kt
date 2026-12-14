package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.data.repository.ProgramRepository.ProgramUiState
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramLive
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.domain.models.ProgramSlot
import com.deseneplay.domain.models.ProgramTarget
import com.deseneplay.domain.models.targetAt
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneHairline
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.navigation.toRoute
import com.deseneplay.ui.viewmodel.ProgramViewModel
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Program TV — the daily guide: a live rail of "ACUM" cards, then one schedule
 * panel per channel, the live slot tinted with its channel accent.
 */
@Composable
fun ProgramScreen(
    navController: NavHostController,
    viewModel: ProgramViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when (val s = state) {
        ProgramUiState.Loading -> Column(
            modifier = modifier.fillMaxSize().padding(PhoneMetrics.Gutter),
        ) {
            Spacer(Modifier.height(80.dp))
            PhoneKicker("Se aduce grila…", color = Ds.colors.gold)
        }

        is ProgramUiState.Error -> Column(
            modifier = modifier.fillMaxSize().padding(PhoneMetrics.Gutter),
        ) {
            Spacer(Modifier.height(80.dp))
            PhoneKicker("Grila nu răspunde", color = Ds.colors.gold)
            Text(
                text = s.message,
                style = Ds.type.body,
                color = Ds.colors.muted,
            )
        }

        is ProgramUiState.Ready -> ProgramContent(
            schedule = s.schedule,
            isStale = s.isStale,
            onNavigate = { target ->
                navController.navigate(target.toRoute().route)
            },
            modifier = modifier,
        )
    }
}

@Composable
private fun ProgramContent(
    schedule: ProgramSchedule,
    isStale: Boolean,
    /** Resolved per tap from the clock, so a slot that started airing mid-session joins live. */
    onNavigate: (ProgramTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The grid holds absolute epoch windows, so "now" comes from the device
    // clock. Deriving it locally keeps the ACUM badge honest for as long as the
    // screen stays open (the server's `now` freezes at render time) and lets the
    // repository keep one schedule for 30 min instead of refetching every 15.
    val nowEpochSec by produceState(initialValue = System.currentTimeMillis() / 1000) {
        while (true) {
            value = System.currentTimeMillis() / 1000
            delay(30_000L)
        }
    }
    val lives = schedule.liveNow(nowEpochSec)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            PhonePageIntro(
                kicker = "Grila",
                title = "Ce rulează azi",
                subtitle = schedule.dayLabel + if (isStale) " · actualizare în așteptare" else "",
                modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
            )
        }

        // ── Now cards ────────────────────────────────────────────────────────
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = PhoneMetrics.Gutter),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(lives, key = { it.channel.name }) { live ->
                    ProgramNowCard(
                        live = live,
                        nowEpochSec = nowEpochSec,
                        onClick = { slot -> onNavigate(slot.targetAt(nowEpochSec)) },
                    )
                }
            }
        }

        // ── One schedule panel per channel ───────────────────────────────────
        val channels = schedule.grid.keys.sortedBy { it.name }
        channels.forEach { channel ->
            val slots = schedule.grid[channel].orEmpty()
            item(key = "col-${channel.name}") {
                PhoneSectionHeading(
                    number = "%02d".format(channel.ordinal + 1),
                    kicker = "AZI PE ${channel.displayLabel().uppercase()}",
                    title = channel.displayLabel(),
                    accent = DsChannelTint.of(channel).accent,
                    modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
                )
            }
            item(key = "panel-${channel.name}") {
                PhonePanel(
                    modifier = Modifier
                        .padding(horizontal = PhoneMetrics.Gutter)
                        .fillMaxWidth(),
                ) {
                    if (slots.isEmpty()) {
                        Text(
                            text = "Nicio emisiune programată.",
                            style = Ds.type.meta,
                            color = Ds.colors.muted,
                            modifier = Modifier.padding(14.dp),
                        )
                    } else {
                        slots.forEachIndexed { index, slot ->
                            ScheduleSlotRow(
                                channel = channel,
                                slot = slot,
                                nowEpochSec = nowEpochSec,
                                onClick = { tapped -> onNavigate(tapped.targetAt(nowEpochSec)) },
                            )
                            if (index != slots.lastIndex) {
                                PhoneHairline(modifier = Modifier.padding(horizontal = 14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Per-channel "now / next" for [epochSec], resolved from the grid so it tracks
 * the device clock. Channels present in either payload are kept, ordered by name;
 * published `live` data is used only as a fallback when a grid is missing.
 */
private fun ProgramSchedule.liveNow(epochSec: Long): List<ProgramLive> {
    val channels = (grid.keys + live.keys).distinct().sortedBy { it.name }
    return channels.map { channel ->
        val slots = grid[channel].orEmpty()
        val published = live[channel]
        ProgramLive(
            channel = channel,
            now = slots.firstOrNull { epochSec in it.startEpochSec..it.endEpochSec } ?: published?.now,
            next = slots.firstOrNull { it.startEpochSec > epochSec } ?: published?.next,
        )
    }
}

/** "● ACUM" card: channel, title, time window and the next slot. */
@Composable
private fun ProgramNowCard(
    live: ProgramLive,
    nowEpochSec: Long,
    onClick: (ProgramSlot) -> Unit,
) {
    val accent = DsChannelTint.of(live.channel).accent
    PhoneCard(
        onClick = { live.now?.let(onClick) },
        modifier = Modifier.width(238.dp),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(6.dp))
                PhoneKicker(
                    text = "Acum · ${live.channel.displayLabel()}",
                    color = accent,
                )
            }
            Text(
                text = live.now?.showTitle ?: "—",
                style = Ds.type.titleMd,
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            live.now?.let { slot ->
                Text(
                    text = timeRange(slot, nowEpochSec),
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                )
            }
            live.next?.let { next ->
                Text(
                    text = "Urmează ${hhmm(next.startEpochSec)} · ${next.showTitle}",
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One slot row, live-highlighted with the channel accent. */
@Composable
private fun ScheduleSlotRow(
    channel: Channel,
    slot: ProgramSlot,
    nowEpochSec: Long,
    onClick: (ProgramSlot) -> Unit,
) {
    val accent = DsChannelTint.of(channel).accent
    val live = nowEpochSec in slot.startEpochSec..slot.endEpochSec
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (live) accent.copy(alpha = 0.14f) else Ds.colors.surface)
            .clickable { onClick(slot) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = hhmm(slot.startEpochSec),
            style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
            color = if (live) accent else Ds.colors.muted,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = slot.showTitle,
            style = Ds.type.titleSm,
            color = if (live) Ds.colors.text else Ds.colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (live) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
    }
}

private fun hhmm(epochSec: Long): String = try {
    SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(epochSec * 1000))
} catch (_: IOException) {
    ""
}

private fun timeRange(slot: ProgramSlot, nowEpochSec: Long): String {
    val started = "început acum ${((nowEpochSec - slot.startEpochSec) / 60).coerceAtLeast(0)} min"
    return "${hhmm(slot.startEpochSec)}–${hhmm(slot.endEpochSec)} · $started"
}
