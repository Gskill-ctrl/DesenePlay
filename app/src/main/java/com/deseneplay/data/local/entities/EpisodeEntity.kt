package com.deseneplay.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "episodes",
    primaryKeys = ["showId", "season", "number"],
    foreignKeys = [ForeignKey(
        entity = ShowEntity::class,
        parentColumns = ["id"],
        childColumns = ["showId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["showId"])]
)
data class EpisodeEntity(
    val showId: String,
    val season: Int,
    val number: Int,
    val name: String,
    val mediaUrl: String,
    val runtimeSeconds: Int,
    val completed: Boolean,
    val available: Boolean,
)