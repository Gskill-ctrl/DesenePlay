package com.deseneplay.domain.models

import androidx.compose.runtime.Immutable

/**
 * A single show in the DesenePlay catalog.
 *
 * `@Immutable` is a compiler hint from `compose-runtime-annotation`, not a UI
 * dependency: without it the compiler treats `List<Episode>` as unstable, so
 * every composable taking a `Show` refused to skip.
 */
@Immutable
data class Show(
    val id: String,
    val title: String,
    val year: Int,
    val channel: Channel,
    val ageRating: AgeRating,
    val genre: String,
    val description: String,
    val imagePath: String,
    val slug: String,
    val type: ShowType,
    val published: Boolean,
    val episodeCount: Int,
    val episodes: List<Episode> = emptyList(),
)

enum class Channel {
    Jetix, CartoonNetwork, Minimax, Boomerang, Unknown
}

enum class AgeRating(val label: String) {
    R3("3+"), R6("6+"), R9("9+"), R12("12+"),
    Unknown("?")
}

enum class ShowType {
    Series, Movie, Miniseries, Unknown
}