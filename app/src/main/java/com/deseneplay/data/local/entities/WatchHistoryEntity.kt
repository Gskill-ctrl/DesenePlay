package com.deseneplay.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(tableName = "watch_history", primaryKeys = ["episode_id"])
data class WatchHistoryEntity(
    @ColumnInfo(name = "episode_id") val episodeId: String,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "completed") val completed: Boolean,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long,
)