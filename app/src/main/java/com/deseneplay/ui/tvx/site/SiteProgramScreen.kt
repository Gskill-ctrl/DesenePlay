package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.data.repository.ProgramRepository.ProgramUiState
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramLive
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.domain.models.ProgramSlot
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.catalogOrder
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.viewmodel.ProgramViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * TV Program — `ui-rework/05-program-tv.kt` and `ui-rework/05-grila-tv.kt`.
 *
 * The reference board contains two separate 1920 x 1080 compositions: four
 * 438 x 430 "now" cards, and the 820 dp channel grid. They used to be stacked
 * into one page, which made neither composition match. The route now exposes
 * both as selected modes: the same route, the same live ViewModel, and a clear
 * way to switch without hiding either reference.
 */
@Composable
fun SiteProgramScreen(
    navController: NavHostController,
    viewModel: ProgramViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showsBySlug by viewModel.showsBySlug.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        when (val s = state) {
            ProgramUiState.Loading -> {
                val loadingFocus = remember { FocusRequester() }
                TvxEntryFocus(loadingFocus, true)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TvxLoading("Se aduce grila TV…")
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = { navController.navigateSiteRoute(Screen.Catalog.route) },
                            focusRequester = loadingFocus,
                        )
                    }
                }
            }

            is ProgramUiState.Error -> {
                val errorFocus = remember { FocusRequester() }
                TvxEntryFocus(errorFocus, true)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "GRILA NU ESTE DISPONIBILĂ",
                            style = siteMono(12, tracking = 1.6f),
                            color = Ds.colors.gold,
                        )
                        Text(
                            text = "Programul nu a putut fi încărcat acum. Încearcă din nou sau întoarce-te în catalog.",
                            style = siteBody(15, 22),
                            color = Ds.colors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SiteButton(
                                label = "Vezi catalogul",
                                onClick = { navController.navigateSiteRoute(Screen.Catalog.route) },
                                focusRequester = errorFocus,
                            )
                            SiteButton(
                                label = "Reîncearcă",
                                onClick = viewModel::retry,
                                variant = SiteButtonVariant.Secondary,
                            )
                        }
                    }
                }
            }

            is ProgramUiState.Ready -> ProgramBody(
                schedule = s.schedule,
                isStale = s.isStale,
                showsBySlug = showsBySlug,
                onShow = { slug -> navController.navigate(Screen.ShowDetail(slug).route) },
                onRetry = viewModel::retry,
                onCatalog = { navController.navigateSiteRoute(Screen.Catalog.route) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProgramBody(
    schedule: ProgramSchedule,
    isStale: Boolean,
    showsBySlug: Map<String, Show>,
    onShow: (String) -> Unit,
    onRetry: () -> Unit,
    onCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowEpochSec by produceState(initialValue = System.currentTimeMillis() / 1000) {
        while (true) {
            value = System.currentTimeMillis() / 1000
            delay(30_000L)
        }
    }
    val channels = remember(schedule) {
        schedule.grid.keys.ifEmpty { schedule.live.keys }.sortedBy { it.catalogOrder() }
    }
    val lives = remember(schedule, nowEpochSec) {
        channels.map { channel ->
            val slots = schedule.grid[channel].orEmpty()
            ProgramLive(
                channel = channel,
                now = slots.firstOrNull { nowEpochSec in it.startEpochSec..it.endEpochSec }
                    ?: schedule.live[channel]?.now,
                next = slots.firstOrNull { it.startEpochSec > nowEpochSec }
                    ?: schedule.live[channel]?.next,
            )
        }
    }
    val liveNow = lives.filter { it.now != null }
    var mode by rememberSaveable { mutableStateOf(SiteProgramMode.Now) }
    val viewState = remember(mode, liveNow.size, channels.size) {
        SiteProgramViewState(
            mode = mode,
            hasLiveNow = liveNow.isNotEmpty(),
            hasGrid = channels.isNotEmpty(),
        )
    }
    val entryFocus = remember { FocusRequester() }
    TvxEntryFocus(entryFocus, key = viewState)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 48.dp,
                end = 48.dp,
                top = if (mode == SiteProgramMode.Now) 31.dp else 24.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (mode == SiteProgramMode.Now) {
                        "ÎN FIECARE ZI · ORA ROMÂNIEI"
                    } else {
                        "GRILA ZILEI · ORA ROMÂNIEI"
                    },
                    style = siteMono(if (mode == SiteProgramMode.Now) 13 else 12, tracking = 1.6f),
                    color = Ds.colors.muted,
                )
                Text(
                    text = if (mode == SiteProgramMode.Now) {
                        "PROGRAMUL TV DESENEPLAY"
                    } else {
                        "CE RULEAZĂ AZI, PE FIECARE CANAL"
                    },
                    style = siteDisplay(if (mode == SiteProgramMode.Now) 76 else 44),
                    color = Ds.colors.text,
                )
                if (mode == SiteProgramMode.Now) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Patru canale care curg toată ziua, ca pe vremuri: blocuri de episoade " +
                            "în ordine, dimineața pentru cei mici, seara pentru toți, reluări noaptea.",
                        style = siteBody(18, 24),
                        color = Ds.colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SiteChoiceChip(
                    label = "Acum",
                    selected = mode == SiteProgramMode.Now,
                    onClick = { mode = SiteProgramMode.Now },
                    accent = Ds.colors.cyan,
                )
                SiteChoiceChip(
                    label = "Toată ziua",
                    selected = mode == SiteProgramMode.Grid,
                    onClick = { mode = SiteProgramMode.Grid },
                    accent = Ds.colors.cyan,
                )
            }
        }

        if (mode == SiteProgramMode.Now) {
            Spacer(Modifier.height(80.dp))
            if (liveNow.isEmpty()) {
                SiteStatePanel(
                    kicker = "NICIO EMISIUNE ACUM",
                    title = "Canalele sunt în pauză",
                    message = "Grila zilei este disponibilă, iar catalogul te așteaptă cu poveștile complete.",
                    primaryLabel = "Vezi grila zilei",
                    onPrimary = { mode = SiteProgramMode.Grid },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    primaryFocus = if (
                        viewState.entryFocusTarget == SiteProgramFocusTarget.RecoveryAction
                    ) {
                        entryFocus
                    } else {
                        null
                    },
                    secondaryLabel = "Vezi catalogul",
                    onSecondary = onCatalog,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(470.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    liveNow.take(4).forEachIndexed { index, live ->
                        SiteNowCard(
                            live = live,
                            nowEpochSec = nowEpochSec,
                            show = live.now?.let { showsBySlug[it.showSlug] },
                            focusRequester = if (
                                index == 0 &&
                                viewState.entryFocusTarget == SiteProgramFocusTarget.FirstNowCard
                            ) {
                                entryFocus
                            } else {
                                null
                            },
                            onClick = { live.now?.let { onShow(it.showSlug) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat((4 - liveNow.size).coerceAtLeast(0)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SiteButton(
                        label = if (isStale) "Reîncarcă · date vechi" else "Reîncarcă",
                        onClick = onRetry,
                        variant = SiteButtonVariant.Secondary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = schedule.dayLabel,
                        style = siteMono(11, tracking = 1f),
                        color = Ds.colors.muted,
                    )
                }
            }
        } else {
            Spacer(Modifier.height(22.dp))
            if (channels.isEmpty()) {
                SiteStatePanel(
                    kicker = "GRILA ESTE GOALĂ",
                    title = "Nu există emisiuni programate",
                    message = "Reîncearcă după următoarea actualizare sau deschide catalogul complet.",
                    primaryLabel = "Reîncearcă",
                    onPrimary = onRetry,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    primaryFocus = entryFocus,
                    secondaryLabel = "Vezi catalogul",
                    onSecondary = onCatalog,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(780.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    channels.forEachIndexed { index, channel ->
                        SiteChannelColumn(
                            channel = channel,
                            slots = schedule.grid[channel].orEmpty(),
                            nowEpochSec = nowEpochSec,
                            onShow = onShow,
                            modifier = Modifier.weight(1f),
                            focusRequester = if (
                                index == 0 &&
                                viewState.entryFocusTarget == SiteProgramFocusTarget.FirstGridSlot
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

/** One reference-sized "ACUM" card: 438 x 430 in the exported frame. */
@Composable
private fun SiteNowCard(
    live: ProgramLive,
    nowEpochSec: Long,
    show: Show?,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = DsChannelTint.of(live.channel).accent
    val now = live.now
    val fraction = now?.let { slotFraction(it, nowEpochSec) } ?: 0f
    SiteCard(
        onClick = onClick,
        modifier = modifier.height(470.dp),
        background = Ds.colors.surface,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, accent, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "CH ${"%02d".format(live.channel.catalogOrder())}",
                        style = siteMono(12, tracking = 0.6f),
                        color = accent,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = live.channel.displayLabel(),
                    style = siteBody(20, 28),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Ds.colors.pink),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "● ACUM",
                        style = siteBody(11, 14, FontWeight.Bold),
                        color = Ds.colors.ink,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row {
                SiteArtwork(
                    showTitle = show?.title ?: "",
                    imagePath = show?.imagePath.orEmpty(),
                    modifier = Modifier.width(140.dp).height(210.dp),
                    shape = RoundedCornerShape(9.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = now?.showTitle ?: "—",
                        style = siteBody(28, 33),
                        color = Ds.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = show?.let { "${it.year} · ${it.genre.ifBlank { "Animație" }}" }
                            ?: "Din arhiva DesenePlay",
                        style = siteBody(11, 16),
                        color = Ds.colors.muted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = now?.let { "${hhmm(it.startEpochSec)}–${hhmm(it.endEpochSec)}" }.orEmpty(),
                        style = siteMono(10, tracking = 0.4f),
                        color = Ds.colors.muted,
                    )
                    Text(
                        text = now?.let {
                            "a început acum ${((nowEpochSec - it.startEpochSec) / 60).coerceAtLeast(0)} min"
                        }.orEmpty(),
                        style = siteBody(10, 14),
                        color = Ds.colors.muted,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            SiteCard(
                onClick = onClick,
                modifier = Modifier.width(250.dp).height(64.dp),
                shape = RoundedCornerShape(32.dp),
                background = Ds.colors.cyan,
                borderColor = Ds.colors.cyan,
                // Outside ring: near-white reads on the page, cyan would merge
                // into the pill.
                focusColor = Ds.colors.focus,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = AppIcons.Play,
                        contentDescription = null,
                        tint = Ds.colors.ink,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Intră în emisie",
                        style = siteBody(15, 19, FontWeight.Bold),
                        color = Ds.colors.ink,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            live.next?.let { next ->
                Text(
                    text = "URMEAZĂ ${hhmm(next.startEpochSec)}",
                    style = siteMono(9, tracking = 0.8f),
                    color = Ds.colors.muted,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = next.showTitle,
                    style = siteBody(14, 18, FontWeight.Bold),
                    color = Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Ds.colors.line),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(accent),
                )
            }
        }
    }
}

/** One 438 x 820 channel column from the grid frame. */
@Composable
private fun SiteChannelColumn(
    channel: Channel,
    slots: List<ProgramSlot>,
    nowEpochSec: Long,
    onShow: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val accent = DsChannelTint.of(channel).accent
    val liveIndex = slots.indexOfFirst { nowEpochSec in it.startEpochSec..it.endEpochSec }
    val visible = if (liveIndex >= 0) {
        slots.drop((liveIndex - 3).coerceAtLeast(0)).take(12)
    } else {
        slots.take(12)
    }

    Column(
        modifier = modifier
            .height(780.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Ds.colors.surface)
            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(18.dp))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(17.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "CH ${"%02d".format(channel.catalogOrder())}",
                    style = siteMono(11, tracking = 0.5f),
                    color = accent,
                )
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = channel.displayLabel(),
                style = siteBody(28, 32),
                color = accent,
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ds.colors.line))
        Spacer(Modifier.height(8.dp))

        if (visible.isEmpty()) {
            Text(
                text = "Nicio emisiune programată.",
                style = siteBody(12, 18),
                color = Ds.colors.muted,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }

        visible.forEachIndexed { index, slot ->
            val live = nowEpochSec in slot.startEpochSec..slot.endEpochSec
            SiteCard(
                onClick = { onShow(slot.showSlug) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(9.dp),
                background = if (live) accent.copy(alpha = 0.10f) else Color.Transparent,
                borderColor = Color.Transparent,
                focusColor = Ds.colors.focus,
                focusRequester = if (index == 0) focusRequester else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (live) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(25.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    // 56 dp was narrower than a lifted "14:35", so the clock
                    // wrapped onto a second line inside its column.
                    Text(
                        text = hhmm(slot.startEpochSec),
                        style = siteMono(10, tracking = 0.2f),
                        color = if (live) accent else Ds.colors.muted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(76.dp),
                    )
                    Text(
                        text = slot.showTitle,
                        style = siteBody(13, 17, if (live) FontWeight.Bold else FontWeight.Normal),
                        color = if (live) Ds.colors.text else Ds.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (live) {
                        Text(
                            text = "ACUM",
                            style = siteMono(10, tracking = 0.5f),
                            color = accent,
                        )
                    }
                }
            }
        }
    }
}

private fun slotFraction(slot: ProgramSlot, nowEpochSec: Long): Float {
    val span = (slot.endEpochSec - slot.startEpochSec).coerceAtLeast(1L)
    return ((nowEpochSec - slot.startEpochSec).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

private fun hhmm(epochSec: Long): String =
    SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(epochSec * 1000))
