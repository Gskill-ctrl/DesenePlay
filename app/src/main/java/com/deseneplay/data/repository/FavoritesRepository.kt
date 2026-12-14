package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.FavoriteDao
import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.toDomain
import com.deseneplay.domain.models.Show
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Singleton
import javax.inject.Inject

/**
 * Repository for my-list (favorites) management.
 */
@Singleton
class FavoritesRepository @Inject constructor(
    private val favoriteDao: FavoriteDao,
    private val showDao: ShowDao,
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Toggle a show in/out of favorites.
     */
    suspend fun toggleFavorite(showId: String) {
        val isFav = favoriteDao.countFavorites(showId) > 0
        if (isFav) {
            favoriteDao.delete(showId)
        } else {
            favoriteDao.upsert(
                com.deseneplay.data.local.entities.FavoriteEntity(
                    showId = showId,
                    addedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    /**
     * The stored flag, read straight from the table.
     *
     * [isFavorite] is a `stateIn` view, so its first value is the
     * `initialValue` placeholder rather than the stored one: a caller that
     * takes `.first()` reads `false` for a show that is in the list, and the
     * detail screen paints "Adaugă" before correcting itself. Callers that
     * need the answer before the first frame use this.
     */
    suspend fun isFavoriteOnce(showId: String): Boolean = favoriteDao.countFavorites(showId) > 0

    /**
     * One show's favorite state, cold: every emission comes from the table, so
     * the first one is already the truth. Follows writes from any screen.
     */
    fun observeFavorite(showId: String): Flow<Boolean> =
        favoriteDao.observeCount(showId).map { it > 0 }

    /**
     * Check if a show is favorited.
     */
    fun isFavorite(showId: String): Flow<Boolean> = favoriteDao.observeCount(showId)
        .map { it > 0 }
        .stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false,
    )

    /**
     * Get all favorited shows with full details.
     */
    fun getFavorites(): Flow<List<Show>> = favoriteDao.observeAll()
        .map { favs ->
            favs.mapNotNull { f ->
                runCatching { showDao.getById(f.showId) }.getOrNull()
            }.map { it.toDomain() }
        }
        .stateIn(
        scope = repositoryScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )
}