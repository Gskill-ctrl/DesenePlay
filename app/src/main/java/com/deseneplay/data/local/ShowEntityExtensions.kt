package com.deseneplay.data.local

import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.entities.WatchHistoryEntity
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import com.deseneplay.domain.models.WatchHistory

// ── ShowEntity ↔ Show ─────────────────────────────────────────

fun ShowEntity.toDomain() = Show(
    id = id,
    title = title,
    year = year,
    channel = channel.toChannel(),
    ageRating = ageRating.toAgeRating(),
    genre = genre,
    description = description,
    imagePath = imagePath,
    slug = slug,
    type = type.toShowType(),
    published = published,
    episodeCount = episodeCount,
    episodes = emptyList(),
)

fun Show.toEntity() = ShowEntity(
    id = id,
    title = title,
    year = year,
    channel = channel.name,
    ageRating = ageRating.name,
    genre = genre,
    description = description,
    imagePath = imagePath,
    slug = slug,
    type = type.name.lowercase(),
    published = published,
    episodeCount = episodeCount,
    lastUpdated = System.currentTimeMillis(),
)

// ── EpisodeEntity ↔ Episode ───────────────────────────────────

fun EpisodeEntity.toEpisode() = Episode(
    id = "$showId-$season-$number",
    showId = showId,
    season = season,
    number = number,
    name = name,
    mediaUrl = mediaUrl,
    runtimeSeconds = runtimeSeconds,
    completed = completed,
    available = available,
)

fun Episode.toEntity(showId: String) = EpisodeEntity(
    showId = showId,
    season = season,
    number = number,
    name = name,
    mediaUrl = mediaUrl,
    runtimeSeconds = runtimeSeconds,
    completed = completed,
    available = available,
)

// ── WatchHistoryEntity ↔ WatchHistory ─────────────────────────

fun WatchHistoryEntity.toDomain() = WatchHistory(
    episodeId = episodeId,
    positionMs = positionMs,
    completed = completed,
    lastPlayedAt = lastPlayedAt,
)

fun WatchHistory.toEntity() = WatchHistoryEntity(
    episodeId = episodeId,
    positionMs = positionMs,
    completed = completed,
    lastPlayedAt = lastPlayedAt,
)

// ── String extension converters ────────────────────────────────

fun String.toChannel(): Channel = try {
    Channel.valueOf(this)
} catch (e: IllegalArgumentException) {
    Channel.Unknown
}

fun String.toAgeRating(): AgeRating = try {
    AgeRating.valueOf(this)
} catch (e: IllegalArgumentException) {
    AgeRating.Unknown
}

fun String.toShowType(): ShowType = try {
    ShowType.valueOf(this.replaceFirstChar { it.uppercase() })
} catch (e: IllegalArgumentException) {
    ShowType.Unknown
}

// ── Catalog ↔ List<ShowEntity> ─────────────────────────────────

fun Catalog.toEntityList(): List<ShowEntity> = shows.map { it.toEntity() }