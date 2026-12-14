package com.deseneplay.ui.navigation

import com.deseneplay.domain.models.ProgramTarget
import com.deseneplay.domain.models.wireSlug
import java.net.URI
import java.net.URLDecoder

/**
 * Sealed class defining all app routes.
 *
 * Primary bottom-nav destinations are objects; secondary/deep-link destinations
 * are data classes that encode their navigation arguments.
 *
 * Deep-link resolution uses [deepLink] to parse `/desene/{slug}/...` paths
 * from the DesenePlay website.
 */
sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Catalog : Screen("catalog")
    object Collections : Screen("collections")
    object MyList : Screen("my_list")
    object Program : Screen("program")
    object Lobby : Screen("lobby")
    object Cinema : Screen("cinema")
    object Settings : Screen("settings")

    /** TV-only destination: full-screen search with the on-screen keyboard. */
    object Search : Screen("search")

    /** TV-only destination: the channel wall behind the header's "Canale Live". */
    object Channels : Screen("channels")

    data class ShowDetail(val slug: String) : Screen("show_detail/$slug")

    data class Watch(
        val showId: String,
        val season: Int,
        val episode: Int,
        val seekPosMs: Long = 0L,
        val channelContext: String? = null,
    ) : Screen("watch/$showId/$season/$episode?seek=$seekPosMs&canal=$channelContext")

    data class Channel(val channel: String) : Screen("channel/$channel")

    companion object {
        /**
         * Resolves a URL path (with optional query string) to a [Screen].
         *
         * Recognised patterns:
         * - `/desene/{slug}/sezon-{n}/episod-{m}/` → [Watch] (with seek/canal from query)
         * - `/desene/{slug}/` → [ShowDetail]
         * - anything else → [Home]
         */
        fun deepLink(url: String): Screen {
            val uri = URI.create(url)
            val path = uri.path?.trimStart('/')?.removeSuffix("/") ?: ""
            val query = uri.query ?: ""
            val params = parseQueryParams(query)

            val parts = path.split("/").filter { it.isNotEmpty() }
            return when {
                // /canale resolves to the Channels wall on both shells instead
                // of falling through to Home.
                parts.size == 1 && parts[0] == "canale" -> Channels
                parts.size >= 4 && parts[0] == "desene" -> Watch(
                    showId = parts[1],
                    season = parts[2].removePrefix("sezon-").toIntOrNull() ?: 1,
                    episode = parts[3].removePrefix("episod-").toIntOrNull() ?: 1,
                    seekPosMs = params["t"]?.toLongOrNull() ?: 0L,
                    channelContext = params["canal"],
                )
                parts.size >= 2 && parts[0] == "desene" -> ShowDetail(parts[1])
                else -> Home
            }
        }

        private fun parseQueryParams(query: String): Map<String, String> {
            if (query.isEmpty()) return emptyMap()
            return query.split("&").associate { pair ->
                val (k, v) = pair.split("=", limit = 2)
                k to URLDecoder.decode(v, "UTF-8")
            }
        }

        /**
         * True when [route] still belongs to the tab [screen]. Detail and
         * player routes keep their parent tab lit; a channel page belongs to
         * the "Canale Live" wall.
         */
        fun isTabRoute(route: String?, screen: Screen): Boolean = when (screen) {
            Home -> route == Home.route ||
                route?.startsWith("show_detail/") == true ||
                route?.startsWith("watch/") == true
            Channels -> route == Channels.route || route?.startsWith("channel/") == true
            else -> route == screen.route
        }

        /** Returns true if this route is a secondary (full-screen) destination. */
        fun isSecondary(route: String?): Boolean =
            route != null && (
                route.startsWith("show_detail/") ||
                route.startsWith("watch/") ||
                route.startsWith("channel/")
            )
    }
}

/**
 * Maps the guide's tap decision ([ProgramTarget]) onto the app's routes.
 *
 * A live target becomes the player at the broadcast minute with the channel
 * context — the route the site's live links open; a past or upcoming target
 * becomes the episode page, the site's plain `/sezon-n/episod-m/` link; a slot
 * that names no episode stays on the series page.
 */
fun ProgramTarget.toRoute(): Screen = when (this) {
    is ProgramTarget.Live -> Screen.Watch(
        showId = showId,
        season = season,
        episode = episode,
        seekPosMs = startAtSec * 1000L,
        channelContext = channel.wireSlug(),
    )
    is ProgramTarget.Episode -> Screen.Watch(showId, season, episode)
    is ProgramTarget.Details -> Screen.ShowDetail(showSlug)
}

/**
 * Data class representing one tab in the bottom navigation bar.
 */
data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)
