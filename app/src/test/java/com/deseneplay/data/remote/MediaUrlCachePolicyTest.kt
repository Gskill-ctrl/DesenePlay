package com.deseneplay.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaUrlCachePolicyTest {
    @Test
    fun `expired signed URLs are evicted before any valid URL`() {
        val entries = mapOf(
            "expired" to CachedMediaUrl("expired", expiresAtMs = 4_000L, lastAccessOrder = 10L),
            "valid" to CachedMediaUrl("valid", expiresAtMs = 20_000L, lastAccessOrder = 20L),
        )

        assertEquals(
            setOf("expired"),
            mediaUrlCacheEvictions(entries, nowMs = 10_000L, expiryMarginMs = 5_000L, maxSize = 10),
        )
    }

    @Test
    fun `capacity evicts least recently used valid URLs`() {
        val entries = mapOf(
            "old" to CachedMediaUrl("old", expiresAtMs = 50_000L, lastAccessOrder = 10L),
            "recent" to CachedMediaUrl("recent", expiresAtMs = 60_000L, lastAccessOrder = 90L),
        )

        assertEquals(
            setOf("old"),
            mediaUrlCacheEvictions(entries, nowMs = 1_000L, expiryMarginMs = 100L, maxSize = 1),
        )
    }
}
