package com.deseneplay.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The app-authored Romanian count labels.
 *
 * These strings are ours, so they have to agree with the number they print.
 * Ingested Show and Episode names are not touched by this formatter — the app
 * reproduces them exactly as the Bootstrap JSON supplies them.
 */
class CountLabelsTest {

    @Test
    fun `one season is singular`() {
        assertEquals("1 sezon", seasonCountLabel(1))
    }

    @Test
    fun `a small plural takes no de`() {
        assertEquals("2 sezoane", seasonCountLabel(2))
        assertEquals("7 sezoane", seasonCountLabel(7))
        assertEquals("19 sezoane", seasonCountLabel(19))
    }

    @Test
    fun `a number ending in one above nineteen still takes de`() {
        // Romanian agreement follows the whole number: "douăzeci și unu de
        // sezoane", never "21 sezoane" and never "21 sezon".
        assertEquals("21 de sezoane", seasonCountLabel(21))
        assertEquals("31 de sezoane", seasonCountLabel(31))
    }

    @Test
    fun `twenty and above take de`() {
        assertEquals("20 de sezoane", seasonCountLabel(20))
    }

    @Test
    fun `zero stays plural`() {
        assertEquals("0 sezoane", seasonCountLabel(0))
    }

    @Test
    fun `the existing labels keep their agreement`() {
        assertEquals("1 desen", showCountLabel(1))
        assertEquals("8 desene", showCountLabel(8))
        assertEquals("26 de desene", showCountLabel(26))
        assertEquals("1 lume de explorat", worldCountLabel(1))
        assertEquals("4 lumi de explorat", worldCountLabel(4))
    }
}
