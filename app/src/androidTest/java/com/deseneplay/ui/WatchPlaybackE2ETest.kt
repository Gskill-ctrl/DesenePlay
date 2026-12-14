package com.deseneplay.ui

import android.content.Context
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.data.local.DesenePlayDatabase
import com.deseneplay.data.local.entities.EpisodeEntity
import com.deseneplay.data.local.entities.ShowEntity
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.data.remote.MediaUrlSource
import com.deseneplay.data.remote.RemoteDataSource
import com.deseneplay.data.repository.CatalogRepository
import com.deseneplay.data.repository.EpisodeRepository
import com.deseneplay.domain.models.Catalog
import com.deseneplay.domain.models.CinemaInfo
import com.deseneplay.domain.models.LobbyInfo
import com.deseneplay.domain.models.ProgramSchedule
import com.deseneplay.ui.screens.WATCH_PLAYER_VIEW_TAG
import com.deseneplay.ui.screens.WatchScreen
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.viewmodel.WatchViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end playback verification against a real Media3/ExoPlayer instance.
 *
 * The show and its two episodes are seeded into the app's Room database with a
 * bundled MP4 (`asset:///qa-playback-fixture.mp4`), then the real [WatchScreen]
 * is hosted in a NavHost. The test asserts the player actually starts, seeks,
 * persists watch progress, and advances to the following episode when playback
 * completes.
 *
 * The fixture lives in the debug source set (`app/src/debug/assets`) so it is
 * available to this test but never shipped in a release build. To regenerate it:
 *
 * ```
 * ffmpeg -f lavfi -i testsrc2=size=320x180:rate=24 \
 *   -f lavfi -i sine=frequency=440:sample_rate=44100 -t 20 \
 *   -c:v libx264 -profile:v baseline -level 3.0 -pix_fmt yuv420p -g 24 \
 *   -c:a aac -b:a 64k -shortest -movflags +faststart qa-playback-fixture.mp4
 * ```
 */
@RunWith(AndroidJUnit4::class)
class WatchPlaybackE2ETest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var db: DesenePlayDatabase
    private lateinit var catalogRepository: CatalogRepository
    private lateinit var episodeRepository: EpisodeRepository
    private lateinit var prefs: DataStorePrefs

    @Before
    fun seedEpisodeFixture() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = DesenePlayDatabase.getDatabase(context)
        prefs = DataStorePrefs(context)

        val remote = object : RemoteDataSource {
            override suspend fun fetchCatalog(): Catalog =
                throw UnsupportedOperationException("Playback test must not hit the network")

            override suspend fun fetchProgramSchedule(): ProgramSchedule =
                throw UnsupportedOperationException("Playback test must not hit the network")

            override suspend fun fetchLobby(): LobbyInfo =
                throw UnsupportedOperationException("Playback test must not hit the network")

            override suspend fun fetchCinema(): CinemaInfo =
                throw UnsupportedOperationException("Playback test must not hit the network")
        }

        catalogRepository = CatalogRepository(
            remote,
            db.showDao(),
            db.episodeDao(),
            prefs,
        )
        episodeRepository = EpisodeRepository(
            object : MediaUrlSource {
                override suspend fun fetch(
                    showSlug: String,
                    season: Int,
                    number: Int,
                    forceRefresh: Boolean,
                ): String = throw UnsupportedOperationException(
                    "Playback test seeds its media URL; it must not fetch an episode page"
                )
            },
            db.showDao(),
            db.episodeDao(),
            db.watchHistoryDao(),
            prefs,
        )

        db.watchHistoryDao().delete("$SHOW_ID-1-1")
        db.watchHistoryDao().delete("$SHOW_ID-1-2")
        db.showDao().upsert(
            ShowEntity(
                id = SHOW_ID,
                title = "QA Playback Fixture",
                year = 2026,
                channel = "Jetix",
                ageRating = "R6",
                genre = "Test",
                description = "Local fixture used by the playback end-to-end test.",
                imagePath = "",
                slug = "qa-playback-fixture",
                type = "series",
                published = true,
                episodeCount = 2,
            )
        )
        db.episodeDao().insertAll(
            listOf(
                EpisodeEntity(
                    showId = SHOW_ID,
                    season = 1,
                    number = 1,
                    name = "Fixture Episode 1",
                    mediaUrl = FIXTURE_URI,
                    runtimeSeconds = 20,
                    completed = false,
                    available = true,
                ),
                EpisodeEntity(
                    showId = SHOW_ID,
                    season = 1,
                    number = 2,
                    name = "Fixture Episode 2",
                    mediaUrl = FIXTURE_URI,
                    runtimeSeconds = 20,
                    completed = false,
                    available = true,
                ),
            )
        )
    }

    @Test
    fun exoPlayer_starts_seeks_savesProgress_and_advancesToNextEpisode() {
        composeRule.setContent {
            DesenePlayTheme {
                val navController = rememberNavController()
                NavHost(navController, startDestination = "start") {
                    composable("start") {
                        LaunchedEffect(Unit) {
                            navController.navigate("watch/$SHOW_ID/1/1")
                        }
                    }
                    composable("watch/{showId}/{season}/{episode}") { entry ->
                        val vm = remember(entry) {
                            WatchViewModel(episodeRepository, catalogRepository, prefs)
                        }
                        WatchScreen(
                            showId = entry.arguments?.getString("showId").orEmpty(),
                            season = entry.arguments?.getString("season")?.toIntOrNull() ?: 1,
                            episode = entry.arguments?.getString("episode")?.toIntOrNull() ?: 1,
                            navController = navController,
                            viewModel = vm,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("S1 E1").assertExists()

        // 1. Playback starts.
        await("ExoPlayer to enter READY and play") {
            val snapshot = playerSnapshot()
            snapshot != null &&
                snapshot.playbackState == Player.STATE_READY &&
                snapshot.isPlaying
        }
        await("playback position to advance") {
            (playerSnapshot()?.positionMs ?: 0L) > 500L
        }

        // 2. Seeking moves the playhead.
        seekTo(8_000L)
        await("seek to 8s to be honoured") {
            val snapshot = playerSnapshot()
            snapshot != null &&
                snapshot.isPlaying &&
                snapshot.positionMs in 7_500L..10_000L
        }

        // 3. The 5-second progress timer persists the post-seek position.
        await("watch history to persist the post-seek position", timeoutMs = 12_000L) {
            val saved = runBlocking { db.watchHistoryDao().get("$SHOW_ID-1-1") }
            saved != null && saved.positionMs >= 7_500L && !saved.completed
        }

        // 4. Finishing the episode advances to the next one and starts it.
        val duration = playerSnapshot()?.durationMs ?: 0L
        assertTrue("fixture duration should be ~20s but was $duration", duration >= 19_000L)
        seekTo(duration - 600L)

        composeRule.waitUntil(timeoutMillis = 15_000L) {
            composeRule.onAllNodesWithText("S1 E2").fetchSemanticsNodes().isNotEmpty()
        }
        await("second episode to start playing") {
            val snapshot = playerSnapshot()
            snapshot != null &&
                snapshot.playbackState == Player.STATE_READY &&
                snapshot.isPlaying
        }
        assertTrue(
            "second episode should start from the beginning",
            (playerSnapshot()?.positionMs ?: Long.MAX_VALUE) < 5_000L,
        )

        val completed = runBlocking { db.watchHistoryDao().get("$SHOW_ID-1-1") }
        assertNotNull("first episode progress should be persisted", completed)
        assertTrue("first episode should be marked complete", completed!!.completed)
        assertTrue(
            "completed position should be near the end, was ${completed.positionMs}",
            completed.positionMs >= 19_000L,
        )
    }

    private data class PlayerSnapshot(
        val playbackState: Int,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
    )

    /** Reads player state on the main thread, as ExoPlayer requires. */
    private fun playerSnapshot(): PlayerSnapshot? {
        var snapshot: PlayerSnapshot? = null
        composeRule.runOnIdle {
            val player = composeRule.activity.window.decorView
                .findViewWithTag<PlayerView>(WATCH_PLAYER_VIEW_TAG)
                ?.player
            if (player != null) {
                snapshot = PlayerSnapshot(
                    playbackState = player.playbackState,
                    isPlaying = player.isPlaying,
                    positionMs = player.currentPosition,
                    durationMs = player.duration.coerceAtLeast(0L),
                )
            }
        }
        return snapshot
    }

    private fun seekTo(positionMs: Long) {
        composeRule.runOnIdle {
            composeRule.activity.window.decorView
                .findViewWithTag<PlayerView>(WATCH_PLAYER_VIEW_TAG)
                ?.player
                ?.seekTo(positionMs)
        }
    }

    private fun await(
        description: String,
        timeoutMs: Long = 15_000L,
        condition: () -> Boolean,
    ) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return
            SystemClock.sleep(100L)
        }
        throw AssertionError("Timed out after ${timeoutMs}ms waiting for $description")
    }

    private companion object {
        const val SHOW_ID = "qa-playback-fixture-show"
        const val FIXTURE_URI = "asset:///qa-playback-fixture.mp4"
    }
}
