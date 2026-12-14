package com.deseneplay.data.local.dao

import androidx.room.*
import androidx.room.OnConflictStrategy
import com.deseneplay.data.local.entities.ShowEntity

@Dao
interface ShowDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(show: ShowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(shows: List<ShowEntity>)

    @Query("DELETE FROM shows")
    suspend fun deleteAll()

    @Query("SELECT * FROM shows")
    suspend fun getAll(): List<ShowEntity>

    @Query("SELECT * FROM shows WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): ShowEntity?

    @Query("SELECT * FROM shows WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ShowEntity?

    @Query("SELECT * FROM shows WHERE title LIKE :query OR description LIKE :query")
    suspend fun search(query: String): List<ShowEntity>

    @Query("SELECT * FROM shows WHERE channel = :channel")
    suspend fun filterByChannel(channel: String): List<ShowEntity>

    @Query("SELECT * FROM shows WHERE ageRating = :ageRating")
    suspend fun filterByAgeRating(ageRating: String): List<ShowEntity>

    @Query("SELECT * FROM shows ORDER BY title ASC")
    suspend fun sortByAlphabetical(): List<ShowEntity>

    @Query("SELECT * FROM shows ORDER BY year DESC")
    suspend fun sortByYear(): List<ShowEntity>
}