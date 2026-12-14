package com.deseneplay.data.remote

/**
 * Resolves the signed MP4 URL for one episode.
 *
 * The catalog bootstrap deliberately ships every `media_url` empty; only an
 * episode page carries the time-limited URL. Implementations fetch that page
 * and return the signed URL, or throw when the episode has no published source.
 */
interface MediaUrlSource {

    /**
     * @param showSlug the show's URL slug (e.g. `timon-pumbaa`).
     * @param forceRefresh bypass any in-memory memo, e.g. after playback failed.
     */
    suspend fun fetch(
        showSlug: String,
        season: Int,
        number: Int,
        forceRefresh: Boolean = false,
    ): String
}
