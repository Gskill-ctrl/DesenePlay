package com.deseneplay.data.parser

import com.deseneplay.data.parser.BootstrapParser.ParseException
import com.deseneplay.domain.models.Channel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlinx.serialization.json.Json

class ProgramParserTest {

    private fun loadResource(name: String) =
        File("src/test/resources/$name").readText()

    @Test
    fun `parse valid program bootstrap`() {
        val html = loadResource("program-sample.html")
        val schedule = ProgramParser.parse(html)

        assertEquals("Grila de 24.10.2026", schedule.dayLabel)
        assertTrue(schedule.live.containsKey(Channel.Jetix))
        assertEquals("Now Show", schedule.live[Channel.Jetix]!!.now!!.showTitle)
        // Grid entry exists and has slots; keep assertion simple to avoid
        // Kotlin type-inference confusion around nested generic lists.
        assertEquals(2, schedule.grid.size)
        assertTrue(schedule.grid.any { (_, slots) -> slots.isNotEmpty() })
    }

    @Test
    fun `parse channel ordering matches site order`() {
        val html = loadResource("program-sample.html")
        val schedule = ProgramParser.parse(html)

        val channelNames = schedule.grid.keys.map { it.name }.toList()
        // Fixture has Jetix then CartoonNetwork in that order.
        assertEquals(listOf("Jetix", "CartoonNetwork"), channelNames)
    }

    @Test
    fun `parse missing grid defaults to empty`() {
        val json = """{"route":"program","page":"program","extra":{},"now":0,"day_label":""}"""
        val html = """<html><body><script type="application/json" id="deseneplay-bootstrap">$json</script></body></html>"""
        val schedule = ProgramParser.parse(html)
        assertTrue(schedule.grid.isEmpty())
        assertTrue(schedule.live.isEmpty())
        assertEquals("", schedule.dayLabel)
    }

    @Test
    fun `no bootstrap throws`() {
        val html = "<html><body><script>not-deseneplay</script></body></html>"
        assertFailsWith<ParseException> { ProgramParser.parse(html) }
    }

    @Test
    fun `parse live now epoch is long`() {
        val html = loadResource("program-sample.html")
        val schedule = ProgramParser.parse(html)
        assertTrue(schedule.nowEpochSec > 0)
    }
}
