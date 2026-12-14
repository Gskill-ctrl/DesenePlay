package com.deseneplay.domain.models

/** A community announcement from the DesenePlay lobby page. */
data class Announcement(
    val id: Long,
    val title: String,
    val body: String,
    val tag: String,
    val createdAtEpochSec: Long,
)

/** Presence + announcements from `/lobby/`. */
data class LobbyInfo(
    val announcements: List<Announcement>,
    val members: Int,
    val online: Int,
)

/** One scheduled watch-party screening from `/cinema/`. */
data class Screening(
    val title: String,
    val startsAtEpochSec: Long,
    val hall: String,
)

/** Cinema hub state: upcoming screenings (may be empty). */
data class CinemaInfo(
    val screenings: List<Screening>,
    val nowEpochSec: Long,
)
