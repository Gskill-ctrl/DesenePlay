package com.deseneplay.ui.tvx.player

import com.deseneplay.domain.models.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The end-of-episode offer, driven directly: raising it, counting it down,
 * cancelling it, and handing over exactly once. No player, no clock, no coroutines.
 */
class NextUpCountdownTest {

    private val queued = episode(season = 1, number = 2, name = "Al doilea")
    private val advanced = mutableListOf<Episode>()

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

    private fun countdown(next: Episode? = queued, seconds: Int = 5) = NextUpCountdown(
        lengthSeconds = seconds,
        nextEpisode = { next },
        onAdvance = { advanced += it },
    )

    @Test
    fun `an episode that ends offers the next one, counts it down, and advances once`() {
        val countdown = countdown(seconds = 5)
        assertNull("nothing to offer mid-episode", countdown.offer)

        countdown.streamEnded(true)
        assertEquals(queued, countdown.offer)
        assertEquals(5, countdown.secondsLeft)

        countdown.tick(1_000L)
        assertEquals(4, countdown.secondsLeft)

        countdown.tick(1_000L * 3)
        assertEquals("down to the last second", 1, countdown.secondsLeft)
        assertTrue("still the viewer's call", advanced.isEmpty())

        countdown.tick(1_000L)
        assertEquals(listOf(queued), advanced)
        assertNull("and only once", countdown.offer)

        countdown.tick(5_000L)
        assertEquals(1, advanced.size)
    }

    @Test
    fun `cancelling the countdown keeps the viewer on the episode`() {
        val countdown = countdown(seconds = 5)
        countdown.streamEnded(true)
        countdown.cancel()
        assertNull(countdown.offer)

        countdown.tick(1_000L * 10)
        assertTrue("nothing advances", advanced.isEmpty())
    }

    @Test
    fun `an episode with no queued follower never offers one`() {
        val countdown = countdown(next = null)
        countdown.streamEnded(true)
        assertNull(countdown.offer)

        countdown.tick(1_000L * 10)
        assertTrue(advanced.isEmpty())
    }

    @Test
    fun `leaving the end of the stream clears the offer and its count`() {
        val countdown = countdown(seconds = 5)
        countdown.streamEnded(true)
        countdown.tick(2_000L)
        assertEquals(3, countdown.secondsLeft)

        countdown.streamEnded(false)
        assertNull(countdown.offer)
        assertEquals("a replay starts from the full count", 5, countdown.secondsLeft)
    }

    @Test
    fun `the next key hands over without waiting for the countdown`() {
        val countdown = countdown()
        countdown.advanceNow()

        assertEquals("mid-episode next still advances", listOf(queued), advanced)
        countdown.streamEnded(true)
        countdown.tick(1_000L * 10)
        assertEquals("and the countdown cannot advance twice", 1, advanced.size)
    }
}
