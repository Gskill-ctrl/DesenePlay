package com.deseneplay.domain.models

import com.deseneplay.ui.navigation.toRoute
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the guide's tap rule to the website's `/program/` links:
 * the slot airing right now opens `/desene/{slug}/sezon-{n}/episod-{m}/?t={offset}&canal={channel}`,
 * a past or upcoming slot opens `/desene/{slug}/sezon-{n}/episod-{m}/`, and a
 * slot with no playable episode stays on the series page.
 */
class ProgramTargetTest {

    private fun slot(episode: ProgramEpisode?) = ProgramSlot(
        channel = Channel.Boomerang,
        startEpochSec = 1_000,
        endEpochSec = 2_000,
        showId = "cx-penelope",
        showTitle = "Peripetiile Penelopei Pitstop",
        showSlug = "peripetiile-penelopei-pitstop",
        episode = episode,
    )

    @Test
    fun `airing now joins the live feed at the broadcast minute`() {
        val target = slot(ProgramEpisode(season = 1, number = 4, available = true)).targetAt(1_402)

        assertEquals(ProgramTarget.Live("cx-penelope", 1, 4, 402, Channel.Boomerang), target)
        // Same target the site links: show slug path, episode, t=402, canal=boomerang.
        assertEquals(
            "watch/cx-penelope/1/4?seek=402000&canal=boomerang",
            target.toRoute().route,
        )
    }

    @Test
    fun `past slot opens its episode page`() {
        val target = slot(ProgramEpisode(1, 4, available = true)).targetAt(2_001)

        assertEquals(ProgramTarget.Episode("cx-penelope", 1, 4), target)
        // Same target the site links: /desene/{slug}/sezon-1/episod-4/, no t, no canal.
        assertEquals("watch/cx-penelope/1/4?seek=0&canal=null", target.toRoute().route)
    }

    @Test
    fun `upcoming slot opens its episode page`() {
        assertEquals(
            ProgramTarget.Episode("cx-penelope", 1, 4),
            slot(ProgramEpisode(1, 4, available = true)).targetAt(999),
        )
    }

    @Test
    fun `past slot with no episode falls back to the series page`() {
        assertEquals(
            ProgramTarget.Details("peripetiile-penelopei-pitstop"),
            slot(null).targetAt(2_001),
        )
    }

    @Test
    fun `airing but unplayable episode falls back to the series page`() {
        assertEquals(
            ProgramTarget.Details("peripetiile-penelopei-pitstop"),
            slot(ProgramEpisode(1, 4, available = false)).targetAt(1_402),
        )
    }

    @Test
    fun `airing slot without an episode falls back to the series page`() {
        assertEquals(
            ProgramTarget.Details("peripetiile-penelopei-pitstop"),
            slot(null).targetAt(1_402),
        )
    }

    @Test
    fun `channel slugs match the site query values`() {
        assertEquals("boomerang", Channel.Boomerang.wireSlug())
        assertEquals("cartoon-network", Channel.CartoonNetwork.wireSlug())
        assertEquals("jetix", Channel.Jetix.wireSlug())
        assertEquals("minimax", Channel.Minimax.wireSlug())
    }
}
