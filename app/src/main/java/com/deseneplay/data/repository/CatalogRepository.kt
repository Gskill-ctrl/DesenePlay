package com.deseneplay.data.repository

import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.local.dao.EpisodeDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.toEpisode
import com.deseneplay.data.local.toDomain
import com.deseneplay.data.local.toEntity
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Singleton
import javax.inject.Inject

/**
 * Repository for catalog data with in-memory cache + Room persistence.
 *
 * - Returns [Catalog] as a [Flow] that emits cached data immediately if fresh (< 24h).
 * - Triggers a background refresh if stale or absent.
 * - Falls back to Room data for partial offline support.
 */
@Singleton
class CatalogRepository @Inject constructor(
    private val remoteDataSource: RemoteDataSource,
    private val showDao: ShowDao,
    private val episodeDao: EpisodeDao,
    private val dataStorePrefs: DataStorePrefs,
) {
    // In-memory cache to avoid reloading from Room on every emission
    private var cachedCatalog: Catalog? = null

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Set when the last [refreshCatalog] fell back to cache after a failure. */
    @Volatile
    var lastRefreshFailed: Boolean = false
        private set

    /** Coalesces concurrent refreshes so one catalog page is downloaded, not N. */
    private val refreshMutex = Mutex()
    private var inFlightRefresh: Deferred<Catalog>? = null

    /**
     * Returns the catalog as a Flow. Emits cached data immediately if available and fresh (< 24h).
     * Triggers a background refresh if stale or absent.
     *
     * "Cached" includes Room, not just this process: before this, a cold start
     * always re-downloaded the 590 KB catalog page because the in-memory copy is
     * empty even when the stored copy is minutes old.
     */
    fun getCatalog(): Flow<Catalog> = flow {
        val now = System.currentTimeMillis()
        val lastRefresh = dataStorePrefs.lastCatalogRefresh.first()
        val isFresh = lastRefresh > 0 && (now - lastRefresh) < TWENTY_FOUR_HOURS

        val local = cachedCatalog ?: loadLocalCatalog()
        if (local != null && local.shows.isNotEmpty()) {
            cachedCatalog = local
            emit(local)
            if (isFresh) return@flow
        }
        // Stale or absent: fetch and emit, otherwise the UI keeps the initial
        // empty catalog until the flow is collected again.
        emit(refreshCatalog())
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Catalog(emptyList()),
    )

    /**
     * Force a refresh from the network. Caches result in Room and updates memory.
     *
     * Concurrent callers (Home and Catalog pull-to-refresh, for example) share a
     * single in-flight download instead of each fetching the ~590 KB catalog page.
     */
    suspend fun refreshCatalog(): Catalog {
        val flight = refreshMutex.withLock {
            inFlightRefresh ?: repositoryScope.async { performRefresh() }.also { inFlightRefresh = it }
        }
        return try {
            flight.await()
        } finally {
            withContext(NonCancellable) {
                refreshMutex.withLock { if (inFlightRefresh === flight) inFlightRefresh = null }
            }
        }
    }

    /** Full catalog from Room (shows + their episodes), or null when empty. */
    private suspend fun loadLocalCatalog(): Catalog? = runCatching {
        val shows = showDao.getAll().map { it.toDomain() }
        if (shows.isEmpty()) return@runCatching null
        val episodesByShow = episodeDao.getAll()
            .map { it.toEpisode() }
            .groupBy { it.showId }
        Catalog(shows = shows.map { it.copy(episodes = episodesByShow[it.id].orEmpty()) })
    }.getOrNull()

    private suspend fun performRefresh(): Catalog = try {
        val remote = remoteDataSource.fetchCatalog()
        saveToRoom(remote)
        cachedCatalog = remote
        lastRefreshFailed = false
        Log.i(TAG, "Catalog refreshed: ${remote.shows.size} shows")
        remote
    } catch (e: Exception) {
        lastRefreshFailed = true
        Log.w(TAG, "Catalog refresh failed", e)
        // Return local cache on failure
        cachedCatalog ?: Catalog(shows = showDao.getAll().map { it.toDomain() })
    }

    private suspend fun saveToRoom(catalog: Catalog) {
        // The wipe below cascades into `episodes`, which would throw away the
        // signed media URLs resolved one episode page at a time. Keep them and
        // re-apply after the insert so a 24 h catalog refresh does not force a
        // re-fetch on the next play.
        val signedUrls = runCatching { episodeDao.getAllWithMediaUrl() }
            .getOrNull()
            .orEmpty()
            .associateBy { it.showId to (it.season to it.number) }

        showDao.deleteAll()
        showDao.upsertAll(catalog.shows.map { it.toEntity() })

        val episodes = catalog.shows.flatMap { show ->
            show.episodes.map { episode ->
                val entity = episode.toEntity(show.id)
                if (entity.mediaUrl.isBlank()) {
                    signedUrls[show.id to (episode.season to episode.number)]
                        ?.let { entity.copy(mediaUrl = it.mediaUrl) }
                        ?: entity
                } else {
                    entity
                }
            }
        }
        if (episodes.isNotEmpty()) episodeDao.insertAll(episodes)

        dataStorePrefs.setLastCatalogRefresh(System.currentTimeMillis())
    }

    /**
     * Get a single show by slug or ID.
     */
    fun getShow(identifier: String): Flow<Show?> = flow {
        val entity = runCatching {
            showDao.getBySlug(identifier) ?: showDao.getById(identifier)
        }.getOrNull()
        // ShowEntity.toDomain() leaves episodes empty; the detail/watch screens
        // need them, so join the episode table here.
        val episodes = entity?.let {
            runCatching { episodeDao.getEpisodesByShow(it.id) }.getOrNull()
                ?.map { row -> row.toEpisode() }
                .orEmpty()
        }.orEmpty()
        emit(entity?.toDomain()?.copy(episodes = episodes))
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    /**
     * Full-text search across titles and descriptions.
     */
    fun search(query: String): Flow<List<Show>> = flow {
        val results = runCatching {
            showDao.search("%$query%")
        }.getOrNull() ?: emptyList()
        emit(results.map { it.toDomain() })
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    /**
     * Filter catalog by channel.
     */
    fun filterByChannel(channel: Channel): Flow<List<Show>> = flow {
        val results = runCatching {
            showDao.filterByChannel(channel.name)
        }.getOrNull() ?: emptyList()
        emit(results.map { it.toDomain() })
    }.stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    companion object {
        private const val TAG = "CatalogRepository"
        private const val TWENTY_FOUR_HOURS = 24 * 60 * 60 * 1000L
    }
}