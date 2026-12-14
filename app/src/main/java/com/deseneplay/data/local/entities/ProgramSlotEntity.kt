package com.deseneplay.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One stored guide slot. The parsed `/program/` page is ~6.4 MB of JSON, so the
 * decoded grid is kept in Room and reused for the guide's 30-minute window
 * instead of being downloaded and parsed on every cold start.
 */
@Entity(tableName = "program_slots")
data class ProgramSlotEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "channel") val channel: String,
    @ColumnInfo(name = "start_epoch_sec") val startEpochSec: Long,
    @ColumnInfo(name = "end_epoch_sec") val endEpochSec: Long,
    @ColumnInfo(name = "show_id") val showId: String,
    @ColumnInfo(name = "show_title") val showTitle: String,
    @ColumnInfo(name = "show_slug") val showSlug: String,
    @ColumnInfo(name = "season") val season: Int?,
    @ColumnInfo(name = "number") val number: Int?,
    @ColumnInfo(name = "available") val available: Boolean?,
)
