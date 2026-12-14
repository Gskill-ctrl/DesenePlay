package com.deseneplay.data.remote

import com.deseneplay.data.parser.BootstrapParser
import com.deseneplay.data.parser.CommunityParser
import com.deseneplay.data.parser.ProgramParser
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import com.deseneplay.domain.models.ProgramSchedule
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches catalog data from DesenePlay.com by parsing the embedded bootstrap JSON.
 *
 * This is the concrete implementation of [RemoteDataSource]. The site has no public API;
 * every page embeds the full catalog in a `<script type="application/json" id="deseneplay-bootstrap">`
 * block. This fetcher fetches the page HTML, extracts that JSON, and parses it into domain models.
 *
 * Conduct: every call passes the [RobotsPolicy] gate (robots.txt + Content-Signal,
 * re-checked daily, fail-closed) and sends the honest [RobotsPolicy.USER_AGENT].
 * Catalog fetches are spaced by at least [MIN_MILLIS_BETWEEN_FETCHES] so the app can
 * never hammer the site even if the UI triggers repeated refreshes.
 *
 * If a real API is built later, a second implementation of [RemoteDataSource] can be dropped in
 * without touching domain or UI code.
 */
@Singleton
class HtmlBootstrapFetcher @Inject constructor(
    private val client: OkHttpClient,
    private val robotsPolicy: RobotsPolicy,
) : RemoteDataSource {

    private val homeUrl = "https://deseneplay.com/"
    private val programUrl = "https://deseneplay.com/program/"
    private val lobbyUrl = "https://deseneplay.com/lobby/"
    private val cinemaUrl = "https://deseneplay.com/cinema/"
    private val lastFetchAt = AtomicLong(0L)

    override suspend fun fetchCatalog(): Catalog {
        val html = fetchHtml(homeUrl)
        return BootstrapParser.parse(html)
    }

    override suspend fun fetchProgramSchedule(): ProgramSchedule {
        val html = fetchHtml(programUrl)
        return ProgramParser.parse(html)
    }

    override suspend fun fetchLobby(): LobbyInfo {
        val html = fetchHtml(lobbyUrl)
        return CommunityParser.parseLobby(html)
    }

    override suspend fun fetchCinema(): CinemaInfo {
        val html = fetchHtml(cinemaUrl)
        return CommunityParser.parseCinema(html)
    }

    /** Robots gate + throttle + honest UA + same-origin GET. */
    private suspend fun fetchHtml(url: String): String {
        robotsPolicy.ensureAllowed()
        throttle()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", RobotsPolicy.USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw FetchException("HTTP ${response.code} fetching $url")
            }
            return response.body?.string()
                ?: throw FetchException("Empty response from $url")
        }
    }

    /** Enforce a minimum gap between catalog fetches; suspend instead of busy-wait. */
    private suspend fun throttle() {
        val last = lastFetchAt.get()
        if (last != 0L) {
            val elapsed = System.currentTimeMillis() - last
            if (elapsed < MIN_MILLIS_BETWEEN_FETCHES) {
                delay(MIN_MILLIS_BETWEEN_FETCHES - elapsed)
            }
        }
        lastFetchAt.set(System.currentTimeMillis())
    }

    companion object {
        /** Polite floor between full-catalog fetches, in milliseconds. */
        const val MIN_MILLIS_BETWEEN_FETCHES = 5_000L
    }
}
