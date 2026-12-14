package com.deseneplay.data.local.dao

import androidx.room.*
import androidx.room.OnConflictStrategy
import com.deseneplay.data.local.entities.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT COUNT(*) FROM favorites WHERE show_id = :showId")
    suspend fun countFavorites(showId: String): Int

    /** Reactive variant so the favorite button and My List follow DB writes. */
    @Query("SELECT COUNT(*) FROM favorites WHERE show_id = :showId")
    fun observeCount(showId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE show_id = :showId")
    suspend fun delete(showId: String)

    @Query("SELECT * FROM favorites ORDER BY added_at DESC")
    suspend fun getAll(): List<FavoriteEntity>

    @Query("SELECT * FROM favorites ORDER BY added_at DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    suspend fun toggle(showId: String) {
        if (countFavorites(showId) > 0) delete(showId)
        else upsert(FavoriteEntity(showId = showId, addedAt = System.currentTimeMillis()))
    }
}