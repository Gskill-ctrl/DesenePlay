package com.deseneplay.data.remote

import com.deseneplay.data.parser.BootstrapParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches the episode page and returns its signed `media_url`.
 *
 * Why this exists: the catalog bootstrap embedded in every page lists all
 * episodes with `media_url: ""`. The signed URL exists only on the episode page
 * (`/desene/{slug}/sezon-{s}/episod-{n}/`), inside the same bootstrap JSON.
 * Without this fetch, a freshly installed app can never play anything and shows
 * the "source in preparation" notice for the whole catalog.
 *
 * Conduct matches the rest of ingestion: the shared [RobotsPolicy] gate, the
 * honest user agent, one request at a time, and a minimum gap between page
 * fetches. A successful URL is memoised until five minutes before its `?e=`
 * expiry, so seeking backwards, retrying, or replaying does not re-download the
 * 110 KB page.
 */
@Singleton
class MediaUrlFetcher @Inject constructor(
    private val client: OkHttpClient,
    private val robotsPolicy: RobotsPolicy,
) : MediaUrlSource {

    private data class Key(val slug: String, val season: Int, val number: Int)

    private val mutex = Mutex()
    private val cache = mutableMapOf<Key, CachedMediaUrl>()
    private var lastFetchAt = 0L
    private var cacheCleanupCounter = 0
    private var nextAccessOrder = 0L

    /** Maximum cache entries before cleanup is triggered */
    private val MAX_CACHE_SIZE = 500
    /** Frequency of cache cleanup (every N fetches) */
    private val CLEANUP_INTERVAL = 50

    override suspend fun fetch(
        showSlug: String,
        season: Int,
        number: Int,
        forceRefresh: Boolean,
    ): String = mutex.withLock {
        val key = Key(showSlug, season, number)
        val cached = cache[key]
        if (!forceRefresh && cached != null && !isExpiring(cached.url)) {
            cache[key] = cached.copy(lastAccessOrder = ++nextAccessOrder)
            return@withLock cached.url
        }

        robotsPolicy.ensureAllowed()
        throttle()

        val pageUrl = "$SITE_URL/desene/$showSlug/sezon-$season/episod-$number/"
        val request = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", RobotsPolicy.USER_AGENT)
            .build()

        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw FetchException("HTTP ${response.code} fetching $pageUrl")
            }
            response.body?.string()
                ?: throw FetchException("Empty response from $pageUrl")
        }

        val catalog = BootstrapParser.parse(html)
        val episode = catalog.shows
            .firstOrNull { it.slug == showSlug }
            ?.episodes
            ?.firstOrNull { it.season == season && it.number == number }
        val mediaUrl = episode?.mediaUrl?.takeIf { it.isNotBlank() }
            ?: throw FetchException("Episode $showSlug S$season E$number has no published source")

        cache[key] = CachedMediaUrl(
            url = mediaUrl,
            expiresAtMs = mediaUrlExpiryMs(mediaUrl),
            lastAccessOrder = ++nextAccessOrder,
        )

        // REMEDIATION: Periodic cleanup to prevent unbounded memory growth
        cacheCleanupCounter++
        if (cacheCleanupCounter % CLEANUP_INTERVAL == 0) {
            cleanupCache()
        }

        mediaUrl
    }

    /** Remove expired or excess cache entries */
    private fun cleanupCache() {
        val expired = mediaUrlCacheEvictions(
            entries = cache,
            nowMs = System.currentTimeMillis(),
            expiryMarginMs = EXPIRY_MARGIN_MS,
            maxSize = MAX_CACHE_SIZE,
        )
        expired.forEach(cache::remove)
    }

    /** One page fetch at a time, spaced by at least [MIN_GAP_MS]. */
    private suspend fun throttle() {
        if (lastFetchAt != 0L) {
            val elapsed = System.currentTimeMillis() - lastFetchAt
            if (elapsed < MIN_GAP_MS) delay(MIN_GAP_MS - elapsed)
        }
        lastFetchAt = System.currentTimeMillis()
    }

    private fun isExpiring(url: String): Boolean {
        val expiry = mediaUrlExpiryMs(url)
        return expiry > 0 && System.currentTimeMillis() > expiry - EXPIRY_MARGIN_MS
    }

    private companion object {
        const val SITE_URL = "https://deseneplay.com"
        const val MIN_GAP_MS = 2_000L
        const val EXPIRY_MARGIN_MS = 5 * 60 * 1000L
    }
}

/** One memoized URL and its recency for bounded cache eviction. */
internal data class CachedMediaUrl(
    val url: String,
    val expiresAtMs: Long,
    val lastAccessOrder: Long,
)

/**
 * Select expired entries first, then evict only the least-recently-used valid
 * entries needed to enforce [maxSize].
 */
internal fun <K> mediaUrlCacheEvictions(
    entries: Map<K, CachedMediaUrl>,
    nowMs: Long,
    expiryMarginMs: Long,
    maxSize: Int,
): Set<K> {
    val expired = entries.filterValues { entry ->
        entry.expiresAtMs > 0 && nowMs > entry.expiresAtMs - expiryMarginMs
    }.keys
    val remainingCount = entries.size - expired.size
    val overflow = (remainingCount - maxSize).coerceAtLeast(0)
    val leastRecentlyUsed = entries.asSequence()
        .filter { (key, _) -> key !in expired }
        .sortedBy { (_, entry) -> entry.lastAccessOrder }
        .take(overflow)
        .map { (key, _) -> key }
        .toSet()
    return expired + leastRecentlyUsed
}

/** Expiry from a signed URL's `?e=` query parameter, or 0 when absent. */
internal fun mediaUrlExpiryMs(url: String): Long {
    val match = """[?&]e=(\d+)""".toRegex().find(url) ?: return 0L
    return match.groupValues[1].toLongOrNull()?.times(1000L) ?: 0L
}
