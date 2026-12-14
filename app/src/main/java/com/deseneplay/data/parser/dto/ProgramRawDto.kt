package com.deseneplay.data.parser.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire DTOs for the `/program/` bootstrap payload:
 * `extra = { grid: {channel: [slot]}, live: {channel: {now, next, offset}}, now, day_label }`
 */

@Serializable
data class ProgramTitleRefDto(
    val id: String = "",
    val title: String = "",
    val slug: String = "",
)

@Serializable
data class ProgramEpisodeDto(
    val season: Int = 1,
    val number: Int = 0,
    val available: Boolean = false,
)

@Serializable
data class ProgramSlotDto(
    val start: Long = 0,
    val end: Long = 0,
    val title: ProgramTitleRefDto = ProgramTitleRefDto(),
    val episode: ProgramEpisodeDto? = null,
)

@Serializable
data class ProgramLiveDto(
    val now: ProgramSlotDto? = null,
    val next: ProgramSlotDto? = null,
    val offset: Int = 0,
)

@Serializable
data class ProgramExtraDto(
    val grid: Map<String, List<ProgramSlotDto>> = emptyMap(),
    val live: Map<String, ProgramLiveDto> = emptyMap(),
    val now: Long = 0,
    @SerialName("day_label") val dayLabel: String = "",
)
