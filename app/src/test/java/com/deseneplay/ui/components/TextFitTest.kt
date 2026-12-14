package com.deseneplay.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Word-boundary truncation.
 *
 * The cases are the audit's own strings: the ticker's "BOOMERA…" and the
 * search row's "2001 · CARTO…", both of which cut the channel name, the token
 * that disambiguates the row.
 */
class TextFitTest {

    @Test
    fun `a string that fits is returned unchanged`() {
        assertEquals("Boomerang", "Boomerang".truncateAtWord(24))
        assertEquals("2001 · JETIX", "2001 · JETIX".truncateAtWord(13))
    }

    @Test
    fun `truncation stops at a space, never inside a word`() {
        // Budget 18 leaves 17 for the head; "2001 · CARTOON NETWORK" cuts to
        // "2001 · CARTOON", which is a whole word.
        assertEquals("2001 · CARTOON…", "2001 · CARTOON NETWORK".truncateAtWord(18))
        assertFalse("2001 · CARTOON…".contains("CARTOO…"))
    }

    @Test
    fun `a separator left dangling by the cut is removed`() {
        assertEquals("Boomerang…", "Boomerang · 1995".truncateAtWord(10))
    }

    @Test
    fun `one long word is cut at the budget`() {
        val result = "Supercalifragilistic".truncateAtWord(8)
        assertTrue(result.endsWith("…"))
        assertEquals(8, result.length)
    }

    @Test
    fun `the result always fits the budget`() {
        val source = "Spider Man: Seria animată · 2003 · CARTOON NETWORK"
        (6..40).forEach { budget ->
            assertTrue(
                "budget $budget overflowed: '${source.truncateAtWord(budget)}'",
                source.truncateAtWord(budget).length <= budget,
            )
        }
    }

    @Test
    fun `a zero budget is empty rather than an ellipsis`() {
        assertEquals("", "Boomerang".truncateAtWord(0))
    }
}
