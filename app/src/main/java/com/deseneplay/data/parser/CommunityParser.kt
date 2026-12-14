package com.deseneplay.data.parser

import com.deseneplay.data.parser.BootstrapParser.ParseException
import com.deseneplay.domain.models.Announcement
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import com.deseneplay.domain.models.Screening
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Parses the `/lobby/` and `/cinema/` page bootstraps.
 *
 * Lobby `extra` carries `announcements` (id/title/body/tag/created_at),
 * `members` (int) and `online` (list of online user ids). Cinema `extra`
 * carries `screenings` (list, currently empty site-wide) and `now` (unix sec).
 */
object CommunityParser {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class AnnouncementRaw(
        val id: Long = 0,
        val title: String = "",
        val body: String = "",
        val tag: String = "",
        @SerialName("created_at") val createdAt: Long = 0,
    )

    @Serializable
    private data class LobbyExtra(
        val announcements: List<AnnouncementRaw> = emptyList(),
        val members: Int = 0,
        val online: JsonElement? = null,
    )

    @Serializable
    private data class ScreeningRaw(
        val title: String = "",
        @SerialName("starts_at") val startsAt: Long = 0,
        val hall: String = "",
    )

    @Serializable
    private data class CinemaExtra(
        val screenings: List<ScreeningRaw> = emptyList(),
        val now: Long = 0,
    )

    @Serializable
    private data class Envelope(val extra: LobbyExtra? = null)

    @Serializable
    private data class CinemaEnvelope(val extra: CinemaExtra? = null)

    fun parseLobby(html: String): LobbyInfo {
        val raw = BootstrapParser.extractBootstrapJson(html)
            ?: throw ParseException("No bootstrap on lobby page")
        val envelope = json.decodeFromString(Envelope.serializer(), raw)
        val extra = envelope.extra ?: throw ParseException("Lobby extra missing")
        return LobbyInfo(
            announcements = extra.announcements.map {
                Announcement(it.id, it.title, it.body, it.tag, it.createdAt)
            },
            members = extra.members,
            // Site sends `online` as int or as a list of session ids, depending on deploy.
            online = when (val node = extra.online) {
                is JsonArray -> node.size
                is JsonPrimitive -> node.intOrNull ?: 0
                else -> 0
            },
        )
    }

    fun parseCinema(html: String): CinemaInfo {
        val raw = BootstrapParser.extractBootstrapJson(html)
            ?: throw ParseException("No bootstrap on cinema page")
        val envelope = json.decodeFromString(CinemaEnvelope.serializer(), raw)
        val extra = envelope.extra ?: throw ParseException("Cinema extra missing")
        return CinemaInfo(
            screenings = extra.screenings.map { Screening(it.title, it.startsAt, it.hall) },
            nowEpochSec = extra.now,
        )
    }
}
