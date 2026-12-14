package com.deseneplay.data.parser

import com.deseneplay.data.parser.dto.ProgramExtraDto
import com.deseneplay.data.parser.dto.ProgramSlotDto
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ProgramEpisode
import com.deseneplay.domain.models.ProgramLive
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.domain.models.ProgramSlot
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * Parses the `/program/` page bootstrap into a [ProgramSchedule].
 *
 * Bootstrap shape: `extra` carries `grid` (channel name -> slot list), `live`
 * (channel name -> now/next/offset), `now` (unix seconds) and `day_label`
 * (e.g. "Grila de 24.10.2026").
 */
object ProgramParser {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    internal data class ProgramBootstrapEnvelope(
        val route: String = "",
        val extra: ProgramExtraDto? = null,
    )

    fun parse(html: String): ProgramSchedule {
        val raw = BootstrapParser.extractBootstrapJson(html)
            ?: throw BootstrapParser.ParseException("Could not extract deseneplay-bootstrap from HTML")
        val envelope = json.decodeFromString<ProgramBootstrapEnvelope>(raw)
        val extra = envelope.extra
            ?: throw BootstrapParser.ParseException("Program bootstrap has no extra payload")
        return ProgramSchedule(
            dayLabel = extra.dayLabel,
            nowEpochSec = extra.now,
            live = extra.live.entries
                .mapNotNull { (name, live) ->
                    val channel = name.toChannelOrNull() ?: return@mapNotNull null
                    channel to ProgramLive(
                        channel = channel,
                        now = live.now?.toSlot(channel),
                        next = live.next?.toSlot(channel),
                    )
                }
                .toMap(),
            grid = extra.grid.entries
                .mapNotNull { (name, slots) ->
                    val channel = name.toChannelOrNull() ?: return@mapNotNull null
                    channel to slots.map { it.toSlot(channel) }
                }
                .toMap(),
        )
    }

    private fun ProgramSlotDto.toSlot(channel: Channel) = ProgramSlot(
        channel = channel,
        startEpochSec = start,
        endEpochSec = end,
        showId = title.id,
        showTitle = title.title,
        showSlug = title.slug,
        // The site's live link needs the episode it is broadcasting, plus whether
        // that episode has a playable source; without it there is nothing to join.
        episode = episode?.let { ProgramEpisode(it.season, it.number, it.available) },
    )

    private fun String.toChannelOrNull(): Channel? = when (lowercase().trim()) {
        "jetix" -> Channel.Jetix
        "cartoon network" -> Channel.CartoonNetwork
        "minimax" -> Channel.Minimax
        "boomerang" -> Channel.Boomerang
        else -> null
    }
}
