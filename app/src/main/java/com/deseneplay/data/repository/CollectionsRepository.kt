package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.ShowDao
import com.deseneplay.data.local.toDomain
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Show
import javax.inject.Singleton
import javax.inject.Inject

/**
 * Derives collections from the catalog using the site's rules.
 */
@Singleton
class CollectionsRepository @Inject constructor(
    private val showDao: ShowDao,
) {
    /**
     * Derive collections from the catalog using the site's rules.
     */
    suspend fun getCollections(): Map<String, List<Show>> {
        val allShows = showDao.getAll().map { it.toDomain() }
        return mapOf(
            "newly-added" to allShows.sortedByDescending { it.year },
            "pre-1990" to allShows.filter { it.year < 1990 },
            "1990s" to allShows.filter { it.year in 1990..1999 },
            "2000s" to allShows.filter { it.year in 2000..2009 },
            "ages-3+" to allShows.filter { it.ageRating == AgeRating.R3 },
            "short-episodes" to allShows.filter {
                it.episodes.any { ep -> ep.runtimeSeconds < 600 } // < 10 min
            },
        )
    }

    /**
     * Get shows in a specific collection.
     */
    suspend fun getCollection(collectionId: String): List<Show> {
        val allShows = showDao.getAll().map { it.toDomain() }
        return when (collectionId) {
            "newly-added" -> allShows.sortedByDescending { it.year }
            "pre-1990" -> allShows.filter { it.year < 1990 }
            "1990s" -> allShows.filter { it.year in 1990..1999 }
            "2000s" -> allShows.filter { it.year in 2000..2009 }
            "ages-3+" -> allShows.filter { it.ageRating == AgeRating.R3 }
            "short-episodes" -> allShows.filter {
                it.episodes.any { ep -> ep.runtimeSeconds < 600 }
            }
            else -> emptyList()
        }
    }
}