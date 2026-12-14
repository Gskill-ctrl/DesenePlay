package com.deseneplay.ui.tvx.site

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ownership rules of the travelling focus ring.
 *
 * The geometry itself is visible on screen; what is not visible is the handoff.
 * Compose reports the outgoing card's unfocus *after* the incoming card has
 * claimed, so a release that simply hid the ring would blank it on every single
 * D-pad move. These two cases are the difference between a ring that flows and a
 * ring that blinks.
 */
class SiteFocusFlowTest {

    private fun rectAt(x: Float, y: Float) = Rect(Offset(x, y), Size(200f, 120f))

    @Test
    fun claimPublishesTheCardsOwnGeometry() {
        val flow = SiteFocusFlow()
        val card = Any()

        flow.claim(card, rectAt(40f, 90f), radiusPx = 14f, color = Color.Red)

        val target = requireNotNull(flow.target)
        assertEquals(40f, target.left, 0f)
        assertEquals(90f, target.top, 0f)
        assertEquals(200f, target.width, 0f)
        // Pill nav items and poster cards are rounded differently; the ring has to
        // carry the radius of whichever card holds it or the travel snaps corners.
        assertEquals(14f, target.radiusPx, 0f)
        assertTrue(flow.held)
    }

    @Test
    fun releaseByAnotherCardLeavesTheRingHeld() {
        val flow = SiteFocusFlow()
        val leaving = Any()
        val arriving = Any()

        flow.claim(leaving, rectAt(0f, 0f), radiusPx = 8f, color = Color.White)
        flow.claim(arriving, rectAt(220f, 0f), radiusPx = 8f, color = Color.White)
        // The old card's unfocus event lands after the new card claimed.
        flow.release(leaving)

        assertTrue("handoff must not blank the ring", flow.held)
        assertEquals(220f, requireNotNull(flow.target).left, 0f)
    }

    @Test
    fun releaseByTheOwnerDropsTheRing() {
        val flow = SiteFocusFlow()
        val card = Any()

        flow.claim(card, rectAt(10f, 20f), radiusPx = 8f, color = Color.White)
        flow.release(card)

        assertFalse(flow.held)
    }

    @Test
    fun releaseWithoutAClaimIsHarmless() {
        val flow = SiteFocusFlow()

        flow.release(Any())

        assertFalse(flow.held)
    }

    @Test
    fun pillRadiusIsClampedToTheShortEdge() {
        val flow = SiteFocusFlow()

        // The nav pills are authored as RoundedCornerShape(999.dp). Unclamped, that
        // radius is larger than the box, and a hop from a wide pill to a narrow one
        // interpolates through a shape the canvas draws as a circle.
        flow.claim(Any(), rectAt(0f, 0f), radiusPx = 100_000f, color = Color.White)

        assertEquals(60f, requireNotNull(flow.target).radiusPx, 0f)
    }

    @Test
    fun aMoveByTheSameCardIsNotAHop() {
        val flow = SiteFocusFlow()
        val card = Any()

        flow.claim(card, rectAt(0f, 0f), radiusPx = 8f, color = Color.White)
        // The row scrolled: the focused card travelled, so the ring has to sit on it
        // exactly instead of animating toward it and lagging behind the list.
        flow.claim(card, rectAt(-160f, 0f), radiusPx = 8f, color = Color.White)

        assertFalse("same holder must snap, not travel", flow.hop)
        assertEquals(-160f, requireNotNull(flow.target).left, 0f)
    }

    @Test
    fun handoffToAnotherCardIsAHop() {
        val flow = SiteFocusFlow()

        flow.claim(Any(), rectAt(0f, 0f), radiusPx = 8f, color = Color.White)
        flow.claim(Any(), rectAt(220f, 0f), radiusPx = 8f, color = Color.White)

        assertTrue(flow.hop)
    }

    @Test
    fun subPixelChurnFromTheFocusLiftDoesNotRewriteTheTarget() {
        val flow = SiteFocusFlow()
        val card = Any()
        flow.claim(card, rectAt(100f, 40f), radiusPx = 8f, color = Color.White)
        val settled = flow.target

        // The card's scale tween reports a rect that grows by fractions of a pixel
        // every frame; each of those used to restart the travel tween.
        flow.claim(card, rectAt(100.4f, 40.3f), radiusPx = 8.2f, color = Color.White)

        assertEquals(settled, flow.target)
    }
}
