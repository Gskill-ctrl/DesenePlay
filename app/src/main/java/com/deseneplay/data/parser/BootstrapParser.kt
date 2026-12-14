package com.deseneplay.data.parser

import com.deseneplay.data.parser.dto.BootstrapRawDto
import com.deseneplay.data.parser.dto.EpisodeRawDto
import com.deseneplay.data.parser.dto.TitleRawDto
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import kotlinx.serialization.json.Json

object BootstrapParser {
    private val bootstrapRegex = Regex(
        """<script\s+type="application/json"\s+id="deseneplay-bootstrap">(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private const val BASE_URL = "https://deseneplay.com"

    /** Extracts the raw bootstrap JSON blob from page HTML, or null when absent. */
    internal fun extractBootstrapJson(html: String): String? =
        bootstrapRegex.find(html)?.groupValues?.get(1)

    fun parse(html: String): Catalog {
        val json = extractBootstrapJson(html)
            ?: throw ParseException("Could not extract deseneplay-bootstrap from HTML")
        val raw = Json { ignoreUnknownKeys = true }.decodeFromString<BootstrapRawDto>(json)
        return raw.toCatalog()
    }

    private fun BootstrapRawDto.toCatalog(): Catalog = Catalog(
        shows = titles.map { it.toShow() },
        lastUpdated = System.currentTimeMillis(),
    )

    private fun TitleRawDto.toShow(): Show = Show(
        id = id,
        title = title,
        year = year,
        channel = channel.toChannel(),
        ageRating = age_rating.toAgeRating(),
        genre = genre,
        description = description,
        imagePath = "$BASE_URL/$image",
        slug = slug,
        type = type.toShowType(),
        published = published == 1,
        episodeCount = episode_count,
        episodes = episodes.map { it.toEpisode(id) },
    )

    private fun EpisodeRawDto.toEpisode(showId: String): Episode = Episode(
        id = id.toString(),
        showId = showId,
        season = season,
        number = number,
        name = name,
        mediaUrl = media_url,
        runtimeSeconds = runtime_seconds.toInt(),
        completed = completed == 1,
        available = available,
    )

    // Channel mapping
    private fun String.toChannel() = when (lowercase()) {
        "jetix" -> Channel.Jetix
        "cartoon network" -> Channel.CartoonNetwork
        "minimax" -> Channel.Minimax
        "boomerang" -> Channel.Boomerang
        else -> Channel.Unknown
    }

    // Age rating mapping
    private fun String.toAgeRating() = when (this) {
        "3+" -> AgeRating.R3
        "6+" -> AgeRating.R6
        "9+" -> AgeRating.R9
        "12+" -> AgeRating.R12
        else -> AgeRating.Unknown
    }

    // Show type mapping
    private fun String.toShowType() = when (lowercase()) {
        "series" -> ShowType.Series
        "movie" -> ShowType.Movie
        "miniseries" -> ShowType.Miniseries
        else -> ShowType.Unknown
    }

    class ParseException(message: String) : RuntimeException(message)
}