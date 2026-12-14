package com.deseneplay.data.remote

import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Polite-ingestion gate for DesenePlay.com, derived from the site's published
 * `robots.txt` and `Content-Signal` (`search=yes, ai-train=no, use=reference`).
 *
 * Every network fetch in the app funnels through [HtmlBootstrapFetcher], so this
 * single gate enforces site conduct app-wide:
 *
 * - `robots.txt` is re-checked once per [REFRESH_INTERVAL_MS] (24 h) per process.
 * - Standard bot semantics on errors: `404`/`410` → no rules (allowed);
 *   unreachable / `401` / `403` / `5xx` → fail closed (blocked) until the next window.
 * - `Content-Signal` with `nosearch`/`search=no` → blocked: the reference/search
 *   use this app relies on would no longer be granted.
 *
 * This app only reads the published bootstrap JSON for in-app browsing with
 * attribution; it never trains models on the content (ai-train=no) and never
 * crawls beyond the single catalog-bearing page.
 */
@Singleton
class RobotsPolicy @Inject constructor(
    private val client: OkHttpClient,
) {

    /** Outcome of evaluating robots.txt + Content-Signal for our fetch. */
    sealed interface Verdict {
        data object Allowed : Verdict
        data class Blocked(val reason: String) : Verdict
    }

    @Volatile
    private var cached: Pair<Long, Verdict>? = null

    /**
     * Throws [FetchException] when the site's published rules currently forbid
     * this app from fetching the catalog page. Cheap to call before every fetch:
     * the check itself costs at most one request per 24 h.
     */
    fun ensureAllowed() {
        val now = System.currentTimeMillis()
        val verdict = cached?.takeIf { now - it.first < REFRESH_INTERVAL_MS }?.second
            ?: runCatching {
                val text = fetchRobotsText()
                if (text == null) Verdict.Allowed else evaluateText(text)
            }.getOrElse {
                // Unreachable robots.txt → fail closed (standard bot semantics).
                Verdict.Blocked("robots.txt unreachable: ${it.message}")
            }.also { result -> cached = now to result }

        if (verdict is Verdict.Blocked) throw FetchException(verdict.reason)
    }

    private fun fetchRobotsText(): String? {
        val request = Request.Builder()
            .url(ROBOTS_URL)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            return when {
                response.code == 404 || response.code == 410 -> null
                !response.isSuccessful -> error("robots.txt HTTP ${response.code}")
                else -> response.body?.string()
            }
        }
    }

    companion object {
        const val USER_AGENT =
            "DesenePlay-Community/1.0 (+community app for deseneplay.com; data (c) deseneplay.com)"
        const val ROBOTS_URL = "https://deseneplay.com/robots.txt"
        private const val REFRESH_INTERVAL_MS = 24 * 60 * 60 * 1000L
        private val UA_TOKENS = listOf("deseneplay-community", "deseneplay-android", "*")

        /**
         * Pure robots + Content-Signal evaluation, side-effect-free for unit tests.
         *
         * Group semantics per RFC 9309: `user-agent` lines open/extend a group's
         * agent set; the first rule line binds that set; a `user-agent` line after
         * bound rules starts a new group. Blocked when any group matching our UA
         * tokens disallows the catalog path (`/`) or the Content-Signal withdraws
         * search/reference use.
         *
         * @param robotsText raw robots.txt body. Callers map an absent file (404)
         *   to [Verdict.Allowed] before calling this.
         */
        fun evaluateText(robotsText: String): Verdict {
            var groupAgents: List<String> = emptyList()
            var groupHasRules = false
            var disallowed = false

            for (raw in robotsText.lines()) {
                val line = raw.substringBefore('#').trim()
                if (line.isEmpty()) continue
                val key = line.substringBefore(':', "").trim().lowercase()
                val value = line.substringAfter(':', "").trim()

                when (key) {
                    "user-agent" -> {
                        // A new user-agent line starts a new group once the current
                        // group already has rules. Both Allow and Disallow bind it;
                        // otherwise the wildcard agent leaks into later groups and
                        // a Disallow meant for training crawlers blocks our app.
                        if (groupHasRules) {
                            groupAgents = emptyList()
                            groupHasRules = false
                        }
                        groupAgents += value.lowercase()
                    }
                    "allow", "disallow" -> {
                        groupHasRules = true
                        if (key == "disallow" && value == "/" && groupAgents.any { it in UA_TOKENS }) {
                            disallowed = true
                        }
                    }
                    // Everything else: site grants more than it withholds.
                }
            }

            if (disallowed) {
                return Verdict.Blocked("Disallowed by robots.txt for this user-agent")
            }

            val signalLine = robotsText.lines()
                .firstOrNull { it.trim().startsWith("Content-Signal", ignoreCase = true) }
                ?.lowercase()
            if (signalLine != null && ("nosearch" in signalLine || "search=no" in signalLine)) {
                return Verdict.Blocked("Content-Signal no longer grants search/reference use")
            }
            return Verdict.Allowed
        }
    }
}
