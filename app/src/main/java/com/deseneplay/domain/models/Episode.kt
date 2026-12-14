package com.deseneplay.domain.models

import androidx.compose.runtime.Immutable

/**
 * A single episode of a show.
 *
 * `@Immutable` lets composables that take an `Episode` skip Recompose.
 */
@Immutable
data class Episode(
    val id: String,
    val showId: String,
    val season: Int,
    val number: Int,
    val name: String,
    val mediaUrl: String,
    val runtimeSeconds: Int,
    val completed: Boolean,
    val available: Boolean,
)