package com.deseneplay.domain.models

/**
 * Entity stored in Room — watch history for an episode.
 */
data class WatchHistory(
    val episodeId: String,
    val positionMs: Long,
    val completed: Boolean,
    val lastPlayedAt: Long,
)