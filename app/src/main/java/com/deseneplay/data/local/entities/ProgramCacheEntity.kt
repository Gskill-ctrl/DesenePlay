package com.deseneplay.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One row (id = 1) with the guide's header and when it was fetched. */
@Entity(tableName = "program_cache")
data class ProgramCacheEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: Int = 1,
    @ColumnInfo(name = "day_label") val dayLabel: String,
    @ColumnInfo(name = "now_epoch_sec") val nowEpochSec: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)
