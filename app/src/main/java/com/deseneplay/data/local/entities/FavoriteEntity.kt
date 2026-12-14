package com.deseneplay.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(tableName = "favorites", primaryKeys = ["show_id"])
data class FavoriteEntity(
    @ColumnInfo(name = "show_id") val showId: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)