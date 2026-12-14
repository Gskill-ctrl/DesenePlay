package com.deseneplay.data.parser

import com.deseneplay.data.parser.BootstrapParser.ParseException
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class CommunityParserTest {

    private fun loadResource(name: String) =
        File("src/test/resources/$name").readText()

    @Test
    fun `parse lobby with real announcements`() {
        val html = loadResource("lobby-sample.html")
        val lobby = CommunityParser.parseLobby(html)

        assertEquals(2, lobby.announcements.size)
        val first = lobby.announcements.first()
        assertEquals(2L, first.id)
        assertEquals("Seara de film începe cu tine", first.title)
        assertEquals("Watch Party", first.tag)
        assertEquals(8, lobby.members)
        assertEquals(0, lobby.online)
    }

    @Test
    fun `parse lobby when online is int not list`() {
        // Current site returns int; parser must handle both int and array shapes.
        val json = """{"extra":{"announcements":[],"members":12,"online":3}}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val lobby = CommunityParser.parseLobby(html)
        assertEquals(3, lobby.online)
        assertEquals(12, lobby.members)
    }

    @Test
    fun `parse lobby when online is an array`() {
        val json = """{"extra":{"announcements":[],"members":4,"online":["a","b"]}}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val lobby = CommunityParser.parseLobby(html)
        assertEquals(2, lobby.online)
    }

    @Test
    fun `parse empty lobby defaults to zero`() {
        val json = """{"extra":{}}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val lobby = CommunityParser.parseLobby(html)
        assertEquals(0, lobby.members)
        assertEquals(0, lobby.online)
        assertTrue(lobby.announcements.isEmpty())
    }

    @Test
    fun `no bootstrap throws`() {
        val html = "<html><body><script>not-deseneplay</script></body></html>"
        assertFailsWith<ParseException> { CommunityParser.parseLobby(html) }
    }

    @Test
    fun `parse cinema with screenings`() {
        val json = """{"extra":{"screenings":[{"title":"Ben 10","starts_at":1792880000,"hall":"SALA PRINCIPALĂ · 01"}],"now":1792872177}}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val cinema = CommunityParser.parseCinema(html)
        assertEquals(1, cinema.screenings.size)
        assertEquals("Ben 10", cinema.screenings[0].title)
        assertEquals("SALA PRINCIPALĂ · 01", cinema.screenings[0].hall)
        assertEquals(1792872177L, cinema.nowEpochSec)
    }

    @Test
    fun `parse empty cinema`() {
        val json = """{"extra":{"screenings":[],"now":1792872177}}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val cinema = CommunityParser.parseCinema(html)
        assertTrue(cinema.screenings.isEmpty())
        assertEquals(1792872177L, cinema.nowEpochSec)
    }
}
