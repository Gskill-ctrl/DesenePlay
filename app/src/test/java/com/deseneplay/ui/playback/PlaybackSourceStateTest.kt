package com.deseneplay.ui.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The contract for "what is the source doing?", which the phone and TV players
 * both render. One table, because the states are one policy.
 */
class PlaybackSourceStateTest {

    @Test
    fun `the state follows the one policy`() {
        val cases = listOf(
            Case(url = null, stalled = false, failed = false, expected = PlaybackSourceState.Loading),
            Case(url = null, stalled = true, failed = false, expected = PlaybackSourceState.Stalled),
            Case(url = "", stalled = false, failed = false, expected = PlaybackSourceState.Missing),
            Case(url = "   ", stalled = false, failed = false, expected = PlaybackSourceState.Missing),
            Case(url = "asset:///ep.mp4", stalled = false, failed = false, expected = PlaybackSourceState.Ready),
            Case(url = "asset:///ep.mp4", stalled = false, failed = true, expected = PlaybackSourceState.Failed),
            Case(url = null, stalled = true, failed = true, expected = PlaybackSourceState.Failed),
            Case(url = "", stalled = false, failed = true, expected = PlaybackSourceState.Failed),
        )
        cases.forEach { case ->
            assertEquals(
                "url=${case.url} stalled=${case.stalled} failed=${case.failed}",
                case.expected,
                playbackSourceState(case.url, case.stalled, case.failed),
            )
        }
    }

    @Test
    fun `the stall timer only fires for an unresolved source`() {
        val timer = SourceStallTimer(timeoutMs = 1_000L)
        assertFalse("a URL never stalls", timer.advanceBy(deltaMs = 5_000L, mediaUrl = "asset:///ep.mp4"))
        assertFalse("half the wait is not a stall", timer.advanceBy(deltaMs = 500L, mediaUrl = null))
        assertFalse("still under", timer.advanceBy(deltaMs = 400L, mediaUrl = null))
        assertTrue("past the wait", timer.advanceBy(deltaMs = 200L, mediaUrl = null))
    }

    @Test
    fun `a URL or a retry clears the accumulated wait`() {
        val timer = SourceStallTimer(timeoutMs = 1_000L)
        timer.advanceBy(deltaMs = 900L, mediaUrl = null)
        assertFalse(
            "a URL wipes the wait",
            timer.advanceBy(deltaMs = 0L, mediaUrl = "asset:///ep.mp4"),
        )
        assertFalse("so the next wait starts over", timer.advanceBy(deltaMs = 900L, mediaUrl = null))

        timer.reset()
        assertFalse("a retry does too", timer.advanceBy(deltaMs = 900L, mediaUrl = null))
        assertTrue(timer.advanceBy(deltaMs = 100L, mediaUrl = null))
    }

    private data class Case(
        val url: String?,
        val stalled: Boolean,
        val failed: Boolean,
        val expected: PlaybackSourceState,
    )
}
