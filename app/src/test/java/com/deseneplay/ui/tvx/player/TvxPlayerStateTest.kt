package com.deseneplay.ui.tvx.player

import androidx.compose.ui.input.key.Key
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.deseneplay.domain.models.Episode
import com.deseneplay.ui.playback.PlaybackSourceState
import com.deseneplay.ui.playback.SOURCE_STALL_TIMEOUT_MS
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The TV player's behaviour, driven through the real [TvxPlayerState].
 *
 * A mocked [Player] and virtual time stand in for the ExoPlayer instance and the
 * hardware, so every state the screen renders — the source cards, the retry, the
 * 15 s stall, the next-up raise, the count — is pinned here. The device test on
 * top of this only has to prove the composable renders these states.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TvxPlayerStateTest {

    private val player = mockk<Player>(relaxed = true)
    private val played = mutableListOf<Episode>()
    private val saved = mutableListOf<Pair<Long, Boolean>>()
    private var refreshes = 0
    private var transportFocusRequests = 0

    /** Seconds, not a quarter-minute, so the 15 s wait is reachable in a test. */
    private val config = TvxPlayerConfig(
        seekStepMs = 10_000L,
        seekDebounceMs = 200L,
        osdTimeoutMs = 2_000L,
        sourceTimeoutMs = 1_000L,
        nextUpSeconds = 5,
        progressSaveMs = 2_000L,
        tickMs = 500L,
    )

    private val queued = episode(season = 1, number = 2, name = "Al doilea")

    private fun episode(season: Int, number: Int, name: String) = Episode(
        id = "show-1-$season-$number",
        showId = "show-1",
        season = season,
        number = number,
        name = name,
        mediaUrl = "asset:///ep.mp4",
        runtimeSeconds = 600,
        completed = false,
        available = true,
    )

    private fun state(
        scope: CoroutineScope,
        next: Episode? = queued,
        onPlayNext: (Episode) -> Unit = { played += it },
    ) = TvxPlayerState(
        player = player,
        config = config,
        scope = scope,
        nextEpisode = { next },
        onPlayNext = onPlayNext,
        onRefreshSource = { refreshes++ },
        onSavePosition = { positionMs, completed -> saved += positionMs to completed },
        onRequestTransportFocus = { transportFocusRequests++ },
    )

    /** Steps the state's clock — it starts itself. Virtual time throughout. */
    private fun TestScope.tick(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    /** The listener the state registered for itself when it was created. */
    private fun listenerOf(): Player.Listener {
        val listener = slot<Player.Listener>()
        verify { player.addListener(capture(listener)) }
        return listener.captured
    }

    private fun playbackError(): PlaybackException = mockk(relaxed = true)

    @Test
    fun `the timings the app ships are the ones tested here`() {
        assertEquals(15_000L, SOURCE_STALL_TIMEOUT_MS)
        assertEquals(SOURCE_STALL_TIMEOUT_MS, TvxPlayerConfig.Default.sourceTimeoutMs)
    }

    @Test
    fun `media keys drive the transport no matter who owns focus`() = runTest {
        every { player.playbackState } returns Player.STATE_READY
        val state = state(backgroundScope)

        assertTrue(state.onKey(Key.MediaPlay))
        verify { player.play() }

        assertTrue(state.onKey(Key.MediaPause))
        verify { player.pause() }

        assertTrue(state.onKey(Key.MediaFastForward))
        tick(config.seekDebounceMs + 1L)
        verify { player.seekTo(config.seekStepMs) }

        assertTrue(state.onKey(Key.MediaNext))
        assertEquals(listOf(queued), played)
    }

    @Test
    fun `a burst of seeks lands as one jump`() = runTest {
        every { player.playbackState } returns Player.STATE_READY
        every { player.currentPosition } returns 1_000L
        val state = state(backgroundScope)

        state.seekBy(config.seekStepMs)
        state.seekBy(config.seekStepMs)
        state.seekBy(-config.seekStepMs)
        verify(exactly = 0) { player.seekTo(any<Long>()) }

        tick(config.seekDebounceMs + 1L)
        verify(exactly = 1) { player.seekTo(11_000L) }
    }

    @Test
    fun `the OSD times out while playing and any key wakes it`() = runTest {
        every { player.isPlaying } returns true
        val state = state(backgroundScope)
        assertTrue("starts visible", state.osdVisible)

        tick(config.osdTimeoutMs.toLong())
        assertFalse("idles out while playing", state.osdVisible)

        assertTrue("a key is not a transport command", state.onKey(Key.DirectionUp))
        assertTrue(state.osdVisible)
    }

    @Test
    fun `the D-pad belongs to the focused control, not to the player`() = runTest {
        val state = state(backgroundScope)
        every { player.playbackState } returns Player.STATE_READY

        assertFalse("the transport row owns its own keys", state.onKey(Key.DirectionRight))

        state.focusChanged(true)
        assertTrue(state.onKey(Key.DirectionDown))
        assertEquals("down enters the transport row", 1, transportFocusRequests)
        assertTrue(state.onKey(Key.DirectionCenter))
        verify { player.play() }

        assertFalse("back always leaves the player", state.onKey(Key.Back))
    }

    @Test
    fun `the play button on the last frame replays instead of doing nothing`() = runTest {
        every { player.playbackState } returns Player.STATE_ENDED
        val state = state(backgroundScope)

        state.togglePlay()

        verify { player.seekTo(0L) }
        verify { player.play() }
    }

    @Test
    fun `progress is saved while playing and once more on the way out`() = runTest {
        every { player.isPlaying } returns true
        every { player.currentPosition } returns 4_000L
        val state = state(backgroundScope)

        tick(config.progressSaveMs.toLong() - config.tickMs)
        assertTrue("not yet", saved.isEmpty())

        tick(config.tickMs)
        assertEquals(listOf(4_000L to false), saved)

        state.close()
        assertEquals(4_000L to false, saved.last())
        assertEquals("the closing save is the last one", 2, saved.size)
    }

    @Test
    fun `a source that never resolves stalls once, and the retry re-arms the wait`() = runTest {
        val state = state(backgroundScope)
        state.mediaUrlChanged(null)

        tick(config.sourceTimeoutMs - config.tickMs)
        assertEquals("still resolving", PlaybackSourceState.Loading, state.source)

        tick(config.tickMs)
        assertEquals("15 s with no source is a stall", PlaybackSourceState.Stalled, state.source)

        state.retry()
        assertEquals("the retry clears the card", PlaybackSourceState.Loading, state.source)
        assertEquals(1, refreshes)

        tick(config.sourceTimeoutMs)
        assertEquals("and the wait runs again", PlaybackSourceState.Stalled, state.source)
        assertEquals("but the viewer is not asked twice", 1, refreshes)
    }

    @Test
    fun `a published URL clears a stall`() = runTest {
        val state = state(backgroundScope)
        state.mediaUrlChanged(null)
        tick(config.sourceTimeoutMs)
        assertEquals(PlaybackSourceState.Stalled, state.source)

        state.mediaUrlChanged("asset:///ep.mp4")
        assertEquals(PlaybackSourceState.Ready, state.source)
    }

    @Test
    fun `nothing is prepared before the surface exists`() = runTest {
        val state = state(backgroundScope)
        state.mediaUrlChanged("asset:///ep.mp4")

        verify(exactly = 0) { player.setMediaItem(any<MediaItem>()) }
        verify(exactly = 0) { player.prepare() }
        assertEquals("the source is known, it just cannot start", PlaybackSourceState.Ready, state.source)

        state.surfaceAvailable()
        verify(exactly = 1) { player.setMediaItem(any<MediaItem>()) }
        verify(exactly = 1) { player.prepare() }
        verify { player.playWhenReady = true }
    }

    @Test
    fun `an error with no surface to retry into is shown, not swallowed`() = runTest {
        val state = state(backgroundScope)
        val listener = listenerOf()
        state.mediaUrlChanged("asset:///ep.mp4")

        listener.onPlayerError(playbackError())

        assertEquals("nothing can be retried, so say so", PlaybackSourceState.Failed, state.source)
        assertEquals("and do not spend the catalog's goodwill", 0, refreshes)
    }

    @Test
    fun `the first player error retries silently, the second is shown`() = runTest {
        val state = state(backgroundScope)
        val listener = listenerOf()
        state.surfaceAvailable()
        state.mediaUrlChanged("asset:///ep.mp4")

        listener.onPlayerError(playbackError())
        assertEquals("an expired signed URL is worth one silent retry", 1, refreshes)
        assertEquals(PlaybackSourceState.Ready, state.source)

        listener.onPlayerError(playbackError())
        assertEquals(PlaybackSourceState.Failed, state.source)

        state.retry()
        assertEquals(2, refreshes)
        assertEquals(PlaybackSourceState.Ready, state.source)
    }

    @Test
    fun `the end of the stream reaches the countdown, and advancing frees this player first`() = runTest {
        val order = mutableListOf<String>()
        every { player.release() } answers { order += "release" }
        val state = state(backgroundScope, onPlayNext = { order += "navigate" })
        val listener = listenerOf()
        assertNull("nothing to offer mid-episode", state.countdown.offer)
        assertFalse(state.isEnded)

        listener.onPlaybackStateChanged(Player.STATE_ENDED)
        assertEquals(queued, state.countdown.offer)
        assertTrue("the end also marks the episode watched", state.isEnded)

        state.countdown.tick(config.nextUpSeconds * 1_000L)
        assertEquals(
            "the outgoing player must be gone before the next screen builds one",
            listOf("release", "navigate"),
            order,
        )
        assertNull("and the offer is spent", state.countdown.offer)
    }
}
