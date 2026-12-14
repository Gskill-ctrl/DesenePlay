package com.deseneplay.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.domain.models.Episode
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.playback.PlaybackSourceState
import com.deseneplay.ui.tvx.player.TvxPlayerConfig
import com.deseneplay.ui.tvx.player.TvxPlayerContent
import com.deseneplay.ui.tvx.player.TvxPlayerFocus
import com.deseneplay.ui.tvx.player.TvxPlayerMeta
import com.deseneplay.ui.tvx.player.TvxPlayerState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The TV player's states, observed on a device.
 *
 * [TvxPlayerContent] is mounted as the real screen mounts it — the same
 * composable, the same [TvxPlayerState], a real Media3 player against the bundled
 * fixture — and driven through the states that had never been seen end to end:
 * the preparation notice for an unpublished source, the stall card and its retry,
 * the refusal after the silent retry, and the next-up raise, countdown, hand-over
 * and dismissal.
 *
 * The state machine's own rules are pinned in `TvxPlayerStateTest` (JVM, virtual
 * time); this suite exists to prove the screen renders them and that a click on
 * the card reaches the state. The screen's ViewModel wiring is out of reach here
 * because the catalog needs the network.
 */
@RunWith(AndroidJUnit4::class)
class TvxPlayerStatesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var player: ExoPlayer
    private lateinit var state: TvxPlayerState
    private var refreshes = 0
    private val played = mutableListOf<Episode>()

    private val next = Episode(
        id = "qa-fixture-1-2",
        showId = SHOW_ID,
        season = 1,
        number = 2,
        name = "Fixture Episode 2",
        mediaUrl = FIXTURE_URI,
        runtimeSeconds = 20,
        completed = false,
        available = true,
    )

    /** Seconds, not a quarter-minute, so the 15 s stall is reachable on a device. */
    private val config = TvxPlayerConfig(
        seekStepMs = 10_000L,
        seekDebounceMs = 200L,
        osdTimeoutMs = 5_000L,
        sourceTimeoutMs = 600L,
        nextUpSeconds = 3,
        progressSaveMs = 5_000L,
        tickMs = 100L,
    )

    @Before
    fun buildPlayer() {
        player = ExoPlayer.Builder(ApplicationProvider.getApplicationContext<Context>()).build()
    }

    /**
     * Release on the player's own thread without going through the compose rule:
     * a TV that finishes the host activity under the test must not turn cleanup
     * into a failure that hides the result.
     */
    @After
    fun releasePlayer() {
        val released = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            player.release()
            released.countDown()
        }
        released.await(5, TimeUnit.SECONDS)
    }

    @Test
    fun anEpisodeWithNoPublishedSource_saysSoInsteadOfSpinning() {
        mount()

        composeRule.runOnIdle { state.mediaUrlChanged("") }

        composeRule.onNodeWithText("Sursa video este în pregătire").assertExists()
        composeRule.onNodeWithText("Se pregătește episodul…").assertDoesNotExist()
    }

    @Test
    fun aSourceThatNeverArrives_stalls_thenRetriesOnTheCard() {
        mount()

        awaitText("Sursa video nu răspunde", 5_000L)
        composeRule.onNodeWithText("Se pregătește episodul…").assertDoesNotExist()

        composeRule.onNodeWithText("Reîncearcă").performClick()
        composeRule.runOnIdle {
            assertEquals("the card asks the catalog for a fresh source", 1, refreshes)
            assertEquals(PlaybackSourceState.Loading, state.source)
        }

        // The wait re-arms and gives up again, on the device.
        awaitText("Sursa video nu răspunde", 5_000L)
    }

    @Test
    fun aSourceThePlayerRefuses_retriesOnce_thenShowsTheFailure() {
        mount()

        // No manual player call: the state loads the item itself once the
        // surface it is given is usable, which is the path the screen takes.
        composeRule.runOnIdle { state.mediaUrlChanged(MISSING_URI) }

        awaitText("Nu putem reda episodul", 20_000L)
        composeRule.runOnIdle {
            assertTrue("the first refusal is retried silently", refreshes >= 1)
            assertEquals(PlaybackSourceState.Failed, state.source)
        }

        composeRule.onNodeWithText("Reîncearcă").performClick()
        composeRule.runOnIdle { assertTrue(refreshes >= 2) }
    }

    @Test
    fun theEndOfAnEpisode_offersTheNextOne_andHandsOverWhenTheCountdownRunsOut() {
        mount()
        playToTheLastSecond()

        // The card's kicker renders uppercased ("URMEAZĂ"), so the wait matches
        // the button the viewer actually presses.
        awaitText("Redă acum", 20_000L)
        composeRule.onNodeWithText("Anulează").assertExists()

        // The countdown runs on the composition's clock — the same clock the app
        // runs on during playback — so the test advances it rather than sleeping.
        var handedOver = false
        repeat(20) {
            if (!handedOver) {
                composeRule.mainClock.advanceTimeBy(500L)
                handedOver = played.isNotEmpty()
            }
        }
        assertTrue(
            "the countdown should hand over within ${config.nextUpSeconds}s, saw ${state.countdown.secondsLeft}s left",
            handedOver,
        )
        assertEquals(listOf(next), played)
        composeRule.onNodeWithText("Redă acum").assertDoesNotExist()
    }

    @Test
    fun dismissingTheNextUpCard_leavesTheViewerOnTheEpisode() {
        mount()
        playToTheLastSecond()

        awaitText("Redă acum", 20_000L)
        composeRule.onNodeWithText("Anulează").performClick()
        composeRule.runOnIdle { assertNull(state.countdown.offer) }

        // Past the countdown it just cancelled, and past the fade-out.
        repeat(10) { composeRule.mainClock.advanceTimeBy(500L) }

        composeRule.runOnIdle {
            assertTrue("nothing auto-plays after a dismissal", played.isEmpty())
        }
        composeRule.onNodeWithText("Redă acum").assertDoesNotExist()
    }

    /** The real composable, the real state, over a real player. */
    private fun mount() {
        composeRule.setContent {
            DesenePlayTheme {
                val scope = rememberCoroutineScope()
                state = remember {
                    TvxPlayerState(
                        player = player,
                        config = config,
                        scope = scope,
                        nextEpisode = { next },
                        onPlayNext = { played += it },
                        onRefreshSource = { refreshes++ },
                        onSavePosition = { _, _ -> },
                        onRequestTransportFocus = { },
                    )
                }
                TvxPlayerContent(
                    state = state,
                    player = player,
                    meta = TvxPlayerMeta(
                        entryKey = "qa-fixture/1/1",
                        title = "QA Playback Fixture",
                        episodeLabel = "S1 E1 · Fixture Episode 1",
                        channel = "Jetix",
                        hasNext = true,
                    ),
                    focus = remember { TvxPlayerFocus() },
                    onBack = { },
                )
            }
        }
    }

    /**
     * Plays the bundled 20 s fixture and jumps to its last second, which is how
     * the end of an episode — and so the next-up card — is reached without a
     * quarter-minute of real playback.
     */
    private fun playToTheLastSecond() {
        // The state prepares behind the surface it is handed, so a black start
        // here would mean the ordering regressed.
        composeRule.runOnIdle { state.mediaUrlChanged(FIXTURE_URI) }
        await("the fixture to report a duration", 30_000L) { durationMs() > 0L }
        composeRule.runOnIdle { player.seekTo((player.duration - 800L).coerceAtLeast(0L)) }
    }

    private fun durationMs(): Long = composeRule.runOnIdle { player.duration.coerceAtLeast(0L) }

    private fun awaitText(text: String, timeoutMs: Long) {
        composeRule.waitUntil(timeoutMs) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun await(description: String, timeoutMs: Long, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return
            SystemClock.sleep(100L)
        }
        throw AssertionError("Timed out after ${timeoutMs}ms waiting for $description")
    }

    private companion object {
        const val SHOW_ID = "qa-fixture-show"
        const val FIXTURE_URI = "asset:///qa-playback-fixture.mp4"
        const val MISSING_URI = "asset:///qa-fixture-that-does-not-exist.mp4"
    }
}
