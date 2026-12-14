package com.deseneplay.ui

import android.content.Context
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.deseneplay.data.local.DesenePlayDatabase
import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.entities.WatchHistoryEntity
import com.deseneplay.data.local.prefs.DataStorePrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue

/**
 * Real-data fixture for the TV instrumented tests.
 *
 * The rows are written through the app's own Room database and DataStore, i.e.
 * the same singletons `TvMainActivity` reads, so Home renders them exactly as it
 * renders a downloaded catalog — nothing about the UI is stubbed. Two details
 * make the run deterministic:
 *
 * - `lastCatalogRefresh` is set to "now", so `CatalogRepository.getCatalog()`
 *   serves the seeded Room rows and returns before scheduling the 590 KB network
 *   refresh (which would wipe and replace the seed mid-test);
 * - every row's id starts with `seed-`, so [clean] removes exactly what the test
 *   wrote and leaves whatever catalog the device already had untouched.
 */
object TvSeed {

    const val SHOW_A = "Seed Aventura"
    const val SHOW_B = "Seed Benzinăria"
    const val SHOW_E = "Seed Ecou"
    const val SHOW_C = "Seed Cactus"
    const val SHOW_D = "Seed Dragon"

    /** Titles on the Jetix shelf, used to assert which shelf the ring is on. */
    val JETIX_TITLES = setOf(SHOW_A, SHOW_B, SHOW_E)

    /** The show the seeded history points at, so it heads Continue Watching. */
    const val HISTORY_SHOW_TITLE = SHOW_A
    const val HISTORY_EPISODE_ID = "seed-a-1-1"

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private suspend fun db(): DesenePlayDatabase = DesenePlayDatabase.getDatabase(context())

    /**
     * Writes the catalog seed, and optionally a part-watched episode.
     *
     * Block body, not `= runBlocking { }`: an expression body infers
     * `kotlin.Unit` from the generic `runBlocking`, and JUnit rejects a
     * `@BeforeClass` whose JVM return type is not `void`.
     */
    fun prepare(withHistory: Boolean) {
        runBlocking {
        val database = db()
        database.showDao().upsertAll(
            listOf(
                show("seed-a", SHOW_A, year = 2010, channel = "Jetix", episodes = 10),
                show("seed-b", SHOW_B, year = 2009, channel = "Jetix", episodes = 5),
                show("seed-e", SHOW_E, year = 2006, channel = "Jetix", episodes = 5),
                show("seed-c", SHOW_C, year = 2008, channel = "CartoonNetwork", episodes = 5),
                show("seed-d", SHOW_D, year = 2007, channel = "CartoonNetwork", episodes = 5),
            ),
        )
        database.episodeDao().insertAll(
            listOf("seed-a", "seed-b", "seed-e", "seed-c", "seed-d").flatMap { id ->
                listOf(
                    episode(id, season = 1, number = 1, "Pilot"),
                    episode(id, season = 1, number = 2, "Continuarea"),
                )
            },
        )

        val prefs = DataStorePrefs(context())
        // "Fresh" for as long as the suite runs, not merely for the next 24 h:
        // `CatalogRepository.getCatalog()` emits the Room rows and then returns
        // without fetching when the cache is fresh. A background refresh in the
        // middle of a test would call `saveToRoom()`, whose wipe cascades into
        // `episodes` and so empties Continue Watching underneath the assertions.
        // [clean] puts a real timestamp back.
        prefs.setLastCatalogRefresh(Long.MAX_VALUE)

        // Through the DAO, not raw SQL: only Room's own writes schedule an
        // invalidation refresh, so a raw delete would leave the observed rail
        // stale and the test would be measuring the wrong thing.
        database.watchHistoryDao().delete(HISTORY_EPISODE_ID)
        if (withHistory) {
            database.watchHistoryDao().upsert(
                WatchHistoryEntity(
                    episodeId = HISTORY_EPISODE_ID,
                    // Part-way through: an in-progress card, not "next up".
                    positionMs = 600_000L,
                    completed = false,
                    lastPlayedAt = System.currentTimeMillis(),
                ),
            )
        }
        }
    }

    /** Removes only the rows [prepare] wrote, then lets the app refresh normally. */
    fun clean() {
        runBlocking {
            val database = db()
            database.openHelper.writableDatabase.apply {
                execSQL("DELETE FROM episodes WHERE showId LIKE 'seed-%'")
                execSQL("DELETE FROM shows WHERE id LIKE 'seed-%'")
                execSQL("DELETE FROM watch_history WHERE episode_id LIKE 'seed-%'")
                execSQL("DELETE FROM favorites WHERE show_id LIKE 'seed-%'")
            }
            // A real timestamp again, so the next launch refreshes the catalog the
            // seed rows were standing in for, and the default profile, so the device
            // is not left showing a test viewer's name.
            DataStorePrefs(context()).apply {
                setLastCatalogRefresh(0L)
            }
        }
    }

    /** The Jetix shelf's titles as the database holds them right now. */
    fun jetixTitles(): Set<String> = runBlocking {
        db().showDao().filterByChannel("Jetix").map { it.title }.toSet()
    }

    /** Every catalog title, so a test can name the poster it focused. */
    fun catalogTitles(): List<String> = runBlocking {
        db().showDao().getAll().map { it.title }
    }

    private fun show(id: String, title: String, year: Int, channel: String, episodes: Int) =
        ShowEntity(
            id = id,
            title = title,
            year = year,
            channel = channel,
            ageRating = "R6",
            genre = "Desene",
            description = "$title — seed row for the instrumented TV tests.",
            imagePath = "",
            slug = id,
            type = "series",
            published = true,
            episodeCount = episodes,
        )

    private fun episode(showId: String, season: Int, number: Int, name: String) = EpisodeEntity(
        showId = showId,
        season = season,
        number = number,
        name = name,
        mediaUrl = "",
        runtimeSeconds = 1_200,
        completed = false,
        available = true,
    )
}

/** The text of whatever currently owns focus, including descendants. */
fun AndroidComposeTestRule<*, *>.focusedText(): String =
    onAllNodes(androidx.compose.ui.test.isFocused())
        .fetchSemanticsNodes()
        .joinToString(" | ") { node -> node.visibleText().joinToString(" ") }

private fun SemanticsNode.visibleText(): List<String> {
    val own = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    return own + children.flatMap { it.visibleText() }
}

/** Waits for focus to arrive on something containing [expected], then asserts it. */
fun AndroidComposeTestRule<*, *>.awaitFocused(expected: String, timeoutMs: Long = 10_000) {
    var last = "<nothing focused>"
    try {
        waitUntil(timeoutMs) {
            last = focusedText()
            last.contains(expected, ignoreCase = true)
        }
    } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError(
            "expected focus on something containing \"$expected\", but focus was on \"$last\"",
            timeout,
        )
    }
}

/**
 * Waits for a focused node whose own text is exactly [label].
 *
 * Needed where a substring match is too loose to mean anything: `"A"` matches
 * "Căutare" case-insensitively, which made a keyboard assertion pass while the
 * ring was still on the rail.
 */
fun AndroidComposeTestRule<*, *>.awaitFocusedExact(label: String, timeoutMs: Long = 10_000) {
    var labels: List<String> = emptyList()
    try {
        waitUntil(timeoutMs) {
            labels = onAllNodes(androidx.compose.ui.test.isFocused())
                .fetchSemanticsNodes()
                .flatMap { it.visibleText() }
            labels.any { it == label }
        }
    } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError("expected focus on \"$label\", but focus was on $labels", timeout)
    }
}

/** Asserts nothing on screen carries [text] (used for "no Continue Watching"). */
fun AndroidComposeTestRule<*, *>.assertAbsent(text: String) {
    waitForIdle()
    val matches = onAllNodes(androidx.compose.ui.test.hasText(text, substring = true))
        .fetchSemanticsNodes()
    assertTrue("\"$text\" should not be on screen, found ${matches.size}", matches.isEmpty())
}

/**
 * Waits for [text] to leave the screen, then asserts it is gone.
 *
 * Used when the test itself changes the data underneath a live screen: a Room
 * write reaches the composition through a flow, so sampling once races the
 * update rather than testing it.
 */
fun AndroidComposeTestRule<*, *>.awaitAbsent(text: String, timeoutMs: Long = 10_000) {
    var count = -1
    try {
        waitUntil(timeoutMs) {
            count = onAllNodes(androidx.compose.ui.test.hasText(text, substring = true))
                .fetchSemanticsNodes().size
            count == 0
        }
    } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError("\"$text\" should have left the screen, still found $count", timeout)
    }
}

/** Top edge of the first node whose text contains [text], in root pixels. */
fun AndroidComposeTestRule<*, *>.topOfText(text: String): Float {
    waitForIdle()
    return onAllNodes(androidx.compose.ui.test.hasText(text, substring = true))
        .fetchSemanticsNodes()
        .minOf { it.boundsInRoot.top }
}

/** Waits until the catalog is on screen (or the gate has given up). */
fun AndroidComposeTestRule<*, *>.awaitHomeReady(timeoutMs: Long = 20_000) {
    waitUntil(timeoutMs) {
        onAllNodes(androidx.compose.ui.test.hasText("Canalele copilăriei", substring = true))
            .fetchSemanticsNodes().isNotEmpty() ||
            onAllNodes(androidx.compose.ui.test.hasText("Catalogul nu s-a încărcat", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
    }
}

