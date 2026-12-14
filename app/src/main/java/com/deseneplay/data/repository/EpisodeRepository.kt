package com.deseneplay.data.repository

import com.deseneplay.data.local.entities.WatchHistoryEntity
import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.dao.WatchHistoryDao
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.local.toDomain
import com.deseneplay.data.local.toEpisode
import com.deseneplay.data.remote.MediaUrlSource
import com.deseneplay.data.remote.mediaUrlExpiryMs
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.WatchHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for episode media URLs and watch history.
 *
 * - Resolves signed media URLs from the episode page, refreshing them 5 minutes
 *   before expiry.
 * - Persists watch progress to Room.
 * - Provides "continue watching" list.
 */
@Singleton
class EpisodeRepository @Inject constructor(
    private val mediaUrlSource: MediaUrlSource,
    private val showDao: ShowDao,
    private val episodeDao: EpisodeDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val dataStorePrefs: DataStorePrefs,
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Returns a playable signed media URL for an episode.
     *
     * The catalog stores every `media_url` empty, so a blank cache entry is the
     * normal cold-install state, not "no source". Resolve it from the episode
     * page; refresh when the cached signature is within five minutes of expiry
     * or when playback asks for a forced re-sign.
     *
     * `showId` may be either the canonical id or the slug (deep links use the
     * slug), which is why the show row is resolved first.
     */
    suspend fun getMediaUrl(
        showId: String,
        season: Int,
        number: Int,
        forceRefresh: Boolean = false,
    ): String {
        val show = runCatching {
            showDao.getById(showId) ?: showDao.getBySlug(showId)
        }.getOrNull()
        val canonicalId = show?.id ?: showId
        val slug = show?.slug ?: showId

        val episode = runCatching {
            episodeDao.getEpisode(canonicalId, season, number)
        }.getOrNull()
        val cachedUrl = episode?.mediaUrl.orEmpty()

        // Signed URLs last ~6 h; re-sign only near expiry so playback does not
        // download an episode page on every open.
        val expiryMs = mediaUrlExpiryMs(cachedUrl)
        val cachedIsFresh = cachedUrl.isNotBlank() &&
            !forceRefresh &&
            (expiryMs <= 0L || System.currentTimeMillis() < expiryMs - EXPIRY_MARGIN_MS)
        if (cachedIsFresh) return cachedUrl

        val resolved = try {
            mediaUrlSource.fetch(slug, season, number, forceRefresh = forceRefresh)
        } catch (e: CancellationException) {
            // Leaving the player cancels the flow; do not turn that into "no source".
            throw e
        } catch (e: Exception) {
            // REMEDIATION: Log the error for debugging instead of silently swallowing
            android.util.Log.w("EpisodeRepository", "Failed to fetch media URL for $slug S$season E$number", e)
            null
        }?.takeIf { it.isNotBlank() }

        if (resolved != null) {
            if (episode != null) {
                runCatching {
                    episodeDao.updateMediaUrl(canonicalId, season, number, resolved)
                }
            }
            return resolved
        }

        // A network failure must not strand an otherwise playable cached URL.
        if (cachedUrl.isNotBlank()) return cachedUrl
        throw EpisodeNotFoundException(canonicalId, season, number)
    }

    /**
     * Persist watch progress.
     *
     * episodeId format: "$showId-$season-$number" (dash-separated).
     * showId may itself contain dashes (e.g. "cx-test"), so we split from the right:
     * the last two segments are season and number; everything before is the showId.
     */
    suspend fun markWatched(episodeId: String, positionMs: Long, completed: Boolean) {
        watchHistoryDao.upsert(
            WatchHistoryEntity(
                episodeId = episodeId,
                positionMs = positionMs,
                completed = completed,
                lastPlayedAt = System.currentTimeMillis(),
            )
        )
        // Also update the episode's completed flag in Room
        runCatching {
            val parts = episodeId.split("-")
            if (parts.size >= 3) {
                val number = parts.last().toIntOrNull()
                val season = parts[parts.size - 2].toIntOrNull()
                val showId = parts.dropLast(2).joinToString("-")
                if (season != null && number != null) {
                    episodeDao.markCompleted(showId, season, number, completed)
                }
            }
        }
    }

    /**
     * Get resume position for an episode.
     */
    fun getProgress(episodeId: String): StateFlow<WatchHistory?> = flow {
        emit(watchHistoryDao.get(episodeId)?.toDomain())
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    /**
     * Get episodes the user was recently watching, in most-recently-played order.
     * The order comes from watch_history (last_played_at DESC); rows whose episode
     * is missing locally are skipped but the relative order is preserved, and we
     * sort defensively so callers never see a shuffled rail.
     */
    fun getContinueWatching(limit: Int = 10): StateFlow<List<Episode>> = flow {
        val history = runCatching {
            watchHistoryDao.getContinueWatching(limit)
        }.getOrNull() ?: emptyList()
        // Fetch full episode details from Room, preserving history order.
        val paired = history.mapNotNull { wh ->
            val parts = wh.episodeId.split("-")
            if (parts.size >= 3) {
                val number = parts.last().toIntOrNull()
                val season = parts[parts.size - 2].toIntOrNull()
                val showId = parts.dropLast(2).joinToString("-")
                if (season != null && number != null) {
                    val entity = runCatching { episodeDao.getEpisode(showId, season, number) }.getOrNull()
                    entity?.let { it to wh.lastPlayedAt }
                } else null
            } else null
        }
        val episodes = paired
            .sortedByDescending { (_, lastPlayedAt) -> lastPlayedAt }
            .map { (entity, _) -> entity.toEpisode() }
        emit(episodes)
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    companion object {
        private const val EXPIRY_MARGIN_MS = 5 * 60 * 1000L
    }

    class EpisodeNotFoundException(
        showId: String,
        season: Int,
        number: Int,
    ) : RuntimeException("Episode not found: show=$showId, S${season}E${number}")
}
