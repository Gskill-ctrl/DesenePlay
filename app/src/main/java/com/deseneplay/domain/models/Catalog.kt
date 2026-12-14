package com.deseneplay.domain.models

/**
 * Full catalog payload parsed from the deseneplay-bootstrap JSON.
 */
data class Catalog(
    val shows: List<Show>,
    val lastUpdated: Long? = null,
)