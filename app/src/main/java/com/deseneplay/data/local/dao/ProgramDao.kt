package com.deseneplay.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.deseneplay.data.local.entities.ProgramCacheEntity
import com.deseneplay.data.local.entities.ProgramSlotEntity

/** The stored TV guide: one header row plus the grid's slots. */
@Dao
interface ProgramDao {

    @Query("SELECT * FROM program_cache WHERE id = 1")
    suspend fun meta(): ProgramCacheEntity?

    @Query("SELECT * FROM program_slots ORDER BY channel, start_epoch_sec")
    suspend fun slots(): List<ProgramSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: ProgramCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSlots(slots: List<ProgramSlotEntity>)

    @Query("DELETE FROM program_slots")
    suspend fun clearSlots()

    /** The header and its slots read in one transaction, or null when empty. */
    @Transaction
    suspend fun load(): StoredGuide? {
        val meta = meta() ?: return null
        return StoredGuide(meta = meta, slots = slots())
    }

    /** Replace the whole guide atomically, so a half-write is never read. */
    @Transaction
    suspend fun save(meta: ProgramCacheEntity, slots: List<ProgramSlotEntity>) {
        clearSlots()
        putMeta(meta)
        insertSlots(slots)
    }

    data class StoredGuide(
        val meta: ProgramCacheEntity,
        val slots: List<ProgramSlotEntity>,
    )
}
