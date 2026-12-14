package com.deseneplay.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Deep-link resolution.
 *
 * `/canale` used to fall through to Home because the phone graph had no Channels
 * destination at all. Ticket 06 adds the destination; this pins the route that
 * reaches it, so a link to the channel wall lands on the channel wall.
 */
class ScreenDeepLinkTest {

    @Test
    fun `canale resolves to the channels wall`() {
        assertEquals(Screen.Channels, Screen.deepLink("/canale"))
        // A trailing slash is how the site prints its own paths.
        assertEquals(Screen.Channels, Screen.deepLink("/canale/"))
    }

    @Test
    fun `a show link still resolves to show detail`() {
        assertEquals(Screen.ShowDetail("timon-pumbaa"), Screen.deepLink("/desene/timon-pumbaa/"))
    }

    @Test
    fun `an episode link still resolves to the player`() {
        // `Screen.deepLink` reads `t` into `seekPosMs` as-is, so 120 arrives as
        // 120 ms. That is the pre-existing mapping — `ProgramTarget.toRoute`
        // multiplies the guide's seconds instead — and this ticket does not
        // change it; the test pins the behaviour it found.
        val target = Screen.deepLink("/desene/timon-pumbaa/sezon-1/episod-2/?t=120&canal=jetix")
        assertEquals(Screen.Watch("timon-pumbaa", 1, 2, 120L, "jetix"), target)
    }

    @Test
    fun `an unknown path still falls back to home`() {
        assertEquals(Screen.Home, Screen.deepLink("/"))
        assertEquals(Screen.Home, Screen.deepLink("/ceva"))
    }
}
