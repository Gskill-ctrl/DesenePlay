package com.deseneplay.domain.models

import androidx.compose.runtime.Immutable

/**
 * The episode a guide slot broadcasts, as the site publishes it on the slot
 * (`episode.season` / `episode.number` / `episode.available`).
 */
@Immutable
data class ProgramEpisode(
    val season: Int,
    val number: Int,
    val available: Boolean,
)

/**
 * One slot in a channel's daily broadcast grid.
 * Times are unix seconds (site timezone: Romania).
 */
@Immutable
data class ProgramSlot(
    val channel: Channel,
    val startEpochSec: Long,
    val endEpochSec: Long,
    val showId: String,
    val showTitle: String,
    val showSlug: String,
    val episode: ProgramEpisode? = null,
)

/**
 * What is on air right now and what comes next on a channel.
 */
@Immutable
data class ProgramLive(
    val channel: Channel,
    val now: ProgramSlot?,
    val next: ProgramSlot?,
)

/**
 * The full daily TV guide (Program TV / "Program TV" page).
 *
 * @param dayLabel localized date line, e.g. "Grila de 24.10.2026"
 * @param nowEpochSec server "now" used to place the live marker
 */
@Immutable
data class ProgramSchedule(
    val dayLabel: String,
    val nowEpochSec: Long,
    val live: Map<Channel, ProgramLive>,
    val grid: Map<Channel, List<ProgramSlot>>,
)

/**
 * Where a guide tap goes.
 *
 * The website's `/program/` grid links the slot that is airing right now to the
 * episode being broadcast, entered at the current minute:
 * `/desene/{slug}/sezon-{n}/episod-{m}/?t={secondsIntoSlot}&canal={channelSlug}`
 * ("Intri în emisie exact de la minutul curent"). Past and upcoming rows link
 * the plain episode page `/desene/{slug}/sezon-{n}/episod-{m}/`; a slot with no
 * episode at all has nothing to open, so it falls back to the series page.
 */
sealed interface ProgramTarget {
    /** Join the channel's live feed: the airing episode, at the broadcast point. */
    data class Live(
        val showId: String,
        val season: Int,
        val episode: Int,
        val startAtSec: Long,
        val channel: Channel,
    ) : ProgramTarget

    /** The episode page of a slot that is not on air (site: `/sezon-{n}/episod-{m}/`). */
    data class Episode(val showId: String, val season: Int, val episode: Int) : ProgramTarget

    /** The series page, for a slot that names no episode. */
    data class Details(val showSlug: String) : ProgramTarget
}

/**
 * The one rule both the grid and the Channel screen use, mirroring the site:
 * a slot airing now whose episode is on the site (and playable) enters the live
 * feed at `now - start`; a past or upcoming slot opens its episode page; a slot
 * that names no episode falls back to the series page.
 */
fun ProgramSlot.targetAt(nowEpochSec: Long): ProgramTarget {
    val airing = nowEpochSec in startEpochSec..endEpochSec
    val playable = episode?.takeIf { it.available && it.number > 0 }
    return when {
        airing && playable != null -> ProgramTarget.Live(
            showId = showId,
            season = playable.season,
            episode = playable.number,
            startAtSec = (nowEpochSec - startEpochSec).coerceAtLeast(0L),
            channel = channel,
        )
        // The site's past and upcoming rows link the episode, not the series.
        !airing && episode != null && episode.number > 0 -> ProgramTarget.Episode(
            showId = showId,
            season = episode.season,
            episode = episode.number,
        )
        else -> ProgramTarget.Details(showSlug)
    }
}

/** The site's channel slug, exactly as its live links carry it (`?canal=cartoon-network`). */
fun Channel.wireSlug(): String = when (this) {
    Channel.Jetix -> "jetix"
    Channel.CartoonNetwork -> "cartoon-network"
    Channel.Minimax -> "minimax"
    Channel.Boomerang -> "boomerang"
    Channel.Unknown -> ""
}
