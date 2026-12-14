package com.deseneplay.data.parser.dto

import kotlinx.serialization.Serializable

@Serializable
data class BootstrapRawDto(
    val route: String,
    val page: String,
    val titles: List<TitleRawDto>,
    val user: UserRawDto? = null,
    val csrf: String? = null,
)

@Serializable
data class TitleRawDto(
    val id: String,
    val title: String,
    val year: Int,
    val duration: Int,
    val genre: String,
    val language: String,
    val description: String,
    val director: String,
    val image: String,
    val published: Int,
    val slug: String,
    val channel: String,
    val age_rating: String,
    val dubbing: String? = null,
    val type: String,
    val favorite: Int,
    val thumb: String,
    val episodes: List<EpisodeRawDto>,
    val episode_count: Int,
)

@Serializable
data class EpisodeRawDto(
    val id: Int,
    val season: Int,
    val number: Int,
    val name: String,
    val media_url: String = "",
    val runtime_seconds: Double = 0.0,
    val created_at: Long = 0L,
    val completed: Int,
    val available: Boolean,
)

@Serializable
data class UserRawDto(val id: Int? = null, val email: String? = null)