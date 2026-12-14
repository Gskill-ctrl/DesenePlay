package com.deseneplay.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** One viewer on this device. No account owns it. */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "avatar_index") val avatarIndex: Int,
    @ColumnInfo(name = "kids") val kids: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
