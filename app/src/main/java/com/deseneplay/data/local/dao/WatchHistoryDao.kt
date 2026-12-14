package com.deseneplay.data.local.dao

import androidx.room.*
import androidx.room.OnConflictStrategy
import com.deseneplay.data.local.entities.WatchHistoryEntity

@Dao
interface WatchHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(history: WatchHistoryEntity)

    @Query("SELECT * FROM watch_history WHERE episode_id = :episodeId LIMIT 1")
    suspend fun get(episodeId: String): WatchHistoryEntity?

    @Query("DELETE FROM watch_history WHERE episode_id = :episodeId")
    suspend fun delete(episodeId: String)

    @Query("SELECT * FROM watch_history WHERE completed = 0 ORDER BY last_played_at DESC LIMIT :limit")
    suspend fun getContinueWatching(limit: Int = 10): List<WatchHistoryEntity>
}