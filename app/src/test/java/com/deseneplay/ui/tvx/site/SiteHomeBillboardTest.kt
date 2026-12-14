package com.deseneplay.ui.tvx.site

import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import kotlin.random.Random
import org.junit.Test

/**
 * Device-free proof for the hero billboard's carousel.
 *
 * "Surprinde-mă" turns the poster ring instead of leaving Home, so the data
 * rules that feed it are the parts that can be proven without a TV: the opening
 * pick, the planned order and the track the ring walks.
 */
class SiteHomeBillboardTest {

    private fun show(
        id: String,
        episodes: Int,
        art: Boolean = true,
    ) = Show(
        id = id,
        title = "Show $id",
        year = 2000,
        channel = Channel.Jetix,
        ageRating = AgeRating.R6,
        genre = "Comedie",
        description = "",
        imagePath = if (art) "file:///poster/$id.jpg" else "",
        slug = id,
        type = ShowType.Series,
        published = true,
        episodeCount = episodes,
    )

    @Test
    fun `opening frame is the storefront pick`() {
        val published = listOf(
            show("short", 4),
            show("long", 40),
            show("no-art", 30, art = false),
            show("mid-1", 12),
        )

        val frame = homeHeroOpening(published)

        assertEquals("long", frame?.show?.id)
        assertEquals(0, frame?.turn)
    }

    @Test
    fun `opening frame is null when the catalog has nothing published`() {
        assertNull(homeHeroOpening(emptyList()))
    }

    @Test
    fun `any seeded carousel order keeps the whole catalog`() {
        val published = (1..8).map { show("s$it", 10) }

        // Seeded so the visit's order is reproducible, every seed owns the same
        // contract: the ring walks each series exactly once before it laps.
        listOf(0L, 1L, 7L, 42L, 1234L).forEach { seed ->
            val order = heroCarouselOrder(published, Random(seed))
            assertEquals(published.map { it.id }.toSet(), order.map { it.id }.toSet())
            assertEquals(published.size, order.distinctBy { it.slug }.size)
        }
    }

    @Test
    fun `the ring's track keeps the visit order and skips series without a poster`() {
        val published = listOf(
            show("a", 10),
            show("no-art", 12, art = false),
            show("b", 11),
            show("c", 9),
        )
        val order = heroCarouselOrder(published, Random(7))

        val pool = heroCarouselPool(order)

        // A card with no artwork would be an empty slot on the ring.
        assertEquals(order.filter { it.imagePath.isNotBlank() }, pool)
        assertEquals(listOf("a", "b", "c"), pool.map { it.id }.sorted())
    }

    @Test
    fun `a catalog with no artwork still gives the ring a track`() {
        val published = listOf(show("s1", 3, art = false), show("s2", 4, art = false))

        assertEquals(published, heroCarouselPool(published))
    }

}
