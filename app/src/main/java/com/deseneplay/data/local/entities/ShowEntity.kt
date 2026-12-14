package com.deseneplay.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shows")
data class ShowEntity(
    @PrimaryKey val id: String,
    val title: String,
    val year: Int,
    val channel: String,
    val ageRating: String,
    val genre: String,
    val description: String,
    val imagePath: String,
    val slug: String,
    val type: String,
    val published: Boolean,
    val episodeCount: Int,
    val lastUpdated: Long? = null,
)