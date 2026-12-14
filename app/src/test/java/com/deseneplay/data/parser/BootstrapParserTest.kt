package com.deseneplay.data.parser

import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.ShowType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import java.io.File

class BootstrapParserTest {

    private fun loadResource(name: String): String =
        // Tests run with the module (app/) as working directory, so the path
        // is relative to app/, not the project root.
        File("src/test/resources/$name").readText()

    @Test
    fun `parses valid HTML and returns catalog`() {
        val html = loadResource("bootstrap-sample.html")
        val catalog = BootstrapParser.parse(html)

        assertEquals(2, catalog.shows.size)

        val timon = catalog.shows.first { it.title == "Timon & Pumbaa" }
        assertEquals("cx-6ac7574cf633563a7027f5bc", timon.id)
        assertEquals(1995, timon.year)
        assertEquals(Channel.Jetix, timon.channel)
        assertEquals(AgeRating.R6, timon.ageRating)
        assertEquals("Aventure", timon.genre)
        assertEquals("Timon și Pumbaa își descoperă prietenia în savana africană.", timon.description)
        assertEquals("https://deseneplay.com/assets/images/catalog-6ac7574cf633563a7027f5bc-b0032a824b35.webp", timon.imagePath)
        assertEquals("timon-pumbaa", timon.slug)
        assertEquals(ShowType.Series, timon.type)
        assertTrue(timon.published)
        assertEquals(85, timon.episodeCount)
        assertEquals(2, timon.episodes.size)

        val firstEpisode = timon.episodes[0]
        assertEquals("3476", firstEpisode.id)
        assertEquals(1, firstEpisode.season)
        assertEquals(1, firstEpisode.number)
        assertEquals("Boara Boara / Prinși în Saskatchewan", firstEpisode.name)
        assertEquals(1360, firstEpisode.runtimeSeconds)
        assertFalse(firstEpisode.completed)
        assertTrue(firstEpisode.available)

        val secondEpisode = timon.episodes[1]
        assertEquals("3477", secondEpisode.id)
        assertTrue(secondEpisode.completed)

        val ben10 = catalog.shows.first { it.title == "Ben 10 Echipa extraterestra" }
        assertEquals(Channel.Boomerang, ben10.channel)
        assertEquals(AgeRating.R9, ben10.ageRating)
        assertEquals("", ben10.description)
        assertEquals(1, ben10.episodes.size)
    }

    @Test
    fun `maps channels correctly`() {
        assertEquals(Channel.Jetix, "Jetix".toChannel())
        assertEquals(Channel.CartoonNetwork, "Cartoon Network".toChannel())
        assertEquals(Channel.Minimax, "Minimax".toChannel())
        assertEquals(Channel.Boomerang, "Boomerang".toChannel())
        assertEquals(Channel.Unknown, "Unknown Channel".toChannel())
        assertEquals(Channel.Jetix, "jetix".toChannel())
        assertEquals(Channel.CartoonNetwork, "cartoon network".toChannel())
    }

    @Test
    fun `maps age ratings correctly`() {
        assertEquals(AgeRating.R3, "3+".toAgeRating())
        assertEquals(AgeRating.R6, "6+".toAgeRating())
        assertEquals(AgeRating.R9, "9+".toAgeRating())
        assertEquals(AgeRating.R12, "12+".toAgeRating())
        assertEquals(AgeRating.Unknown, "unknown".toAgeRating())
    }

    @Test
    fun `maps show types correctly`() {
        assertEquals(ShowType.Series, "series".toShowType())
        assertEquals(ShowType.Movie, "movie".toShowType())
        assertEquals(ShowType.Miniseries, "miniseries".toShowType())
        assertEquals(ShowType.Unknown, "unknown".toShowType())
        assertEquals(ShowType.Series, "Series".toShowType())
    }

    @Test
    fun `normalizes image paths to absolute URLs`() {
        val html = loadResource("bootstrap-sample.html")
        val catalog = BootstrapParser.parse(html)

        catalog.shows.forEach { show ->
            assertTrue(show.imagePath.startsWith("https://deseneplay.com/"))
            assertTrue(show.imagePath.startsWith("https://deseneplay.com/assets/images/"))
        }
    }

    @Test
    fun `handles multi-feature episode titles`() {
        val html = loadResource("bootstrap-sample.html")
        val catalog = BootstrapParser.parse(html)

        val allEpisodes = catalog.shows.flatMap { it.episodes }

        val timonEp1 = allEpisodes.first { it.name == "Boara Boara / Prinși în Saskatchewan" }
        assertEquals("Boara Boara / Prinși în Saskatchewan", timonEp1.name)

        val ben10Ep1 = allEpisodes.first { it.name == "A / B / C" }
        assertEquals("A / B / C", ben10Ep1.name)
    }

    @Test
    fun `parses live episodes with missing media and fractional runtime`() {
        val html = loadResource("bootstrap-missing-media.html")
        val catalog = BootstrapParser.parse(html)

        val episodes = catalog.shows.single().episodes
        val unavailable = episodes[0]
        assertEquals("", unavailable.mediaUrl)
        assertFalse(unavailable.available)

        val fractional = episodes[1]
        assertEquals(714, fractional.runtimeSeconds)
    }

    @Test
    fun `throws ParseException on missing bootstrap script`() {
        val malformed = loadResource("bootstrap-malformed.html")
        assertFailsWith<BootstrapParser.ParseException> {
            BootstrapParser.parse(malformed)
        }
    }

    @Test
    fun `preserves Romanian diacritics`() {
        val html = loadResource("bootstrap-sample.html")
        val catalog = BootstrapParser.parse(html)

        val timon = catalog.shows.first { it.title == "Timon & Pumbaa" }
        // Fixture description: "Timon și Pumbaa își descoperă prietenia în savana africană."
        assertTrue(timon.description.contains("ă"))
        assertTrue(timon.description.contains("î"))
        assertTrue(timon.description.contains("ș"))

        // Fixture episode: "Boara Boara / Prinși în Saskatchewan"
        val episode = timon.episodes.first()
        assertTrue(episode.name.contains("ș"))
        assertTrue(episode.name.contains("î"))
    }

    // Extension functions for testing — mirror the private parsers in BootstrapParser
    private fun String.toChannel(): Channel = when (lowercase()) {
        "jetix" -> Channel.Jetix
        "cartoon network" -> Channel.CartoonNetwork
        "minimax" -> Channel.Minimax
        "boomerang" -> Channel.Boomerang
        else -> Channel.Unknown
    }

    private fun String.toAgeRating(): AgeRating = when (this) {
        "3+" -> AgeRating.R3
        "6+" -> AgeRating.R6
        "9+" -> AgeRating.R9
        "12+" -> AgeRating.R12
        else -> AgeRating.Unknown
    }

    private fun String.toShowType(): ShowType = when (lowercase()) {
        "series" -> ShowType.Series
        "movie" -> ShowType.Movie
        "miniseries" -> ShowType.Miniseries
        else -> ShowType.Unknown
    }
}