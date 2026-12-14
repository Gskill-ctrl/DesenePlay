package com.deseneplay.data.local.dao

import androidx.room.*
import androidx.room.OnConflictStrategy
import com.deseneplay.data.local.entities.EpisodeEntity

@Dao
interface EpisodeDao {

    @Query("SELECT * FROM episodes WHERE showId = :showId ORDER BY season, number")
    suspend fun getEpisodesByShow(showId: String): List<EpisodeEntity>

    @Query("SELECT * FROM episodes")
    suspend fun getAll(): List<EpisodeEntity>

    @Query("SELECT * FROM episodes WHERE showId = :showId AND season = :season AND number = :number LIMIT 1")
    suspend fun getEpisode(showId: String, season: Int, number: Int): EpisodeEntity?

    @Query("UPDATE episodes SET mediaUrl = :url WHERE showId = :showId AND season = :season AND number = :number")
    suspend fun updateMediaUrl(showId: String, season: Int, number: Int, url: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(episodes: List<EpisodeEntity>)

    /** Episodes with a resolved signed media URL (survives catalog refreshes). */
    @Query("SELECT * FROM episodes WHERE mediaUrl != ''")
    suspend fun getAllWithMediaUrl(): List<EpisodeEntity>

    @Query("UPDATE episodes SET completed = :completed WHERE showId = :showId AND season = :season AND number = :number")
    suspend fun markCompleted(showId: String, season: Int, number: Int, completed: Boolean)
}