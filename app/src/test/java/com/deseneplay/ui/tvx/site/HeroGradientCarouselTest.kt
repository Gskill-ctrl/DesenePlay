package com.deseneplay.ui.tvx.site

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Device-free proof for the gradientslider maths the hero now runs on.
 *
 * The ring's look is three numbers per card (yaw, depth, scale) and one wrap
 * rule; both are pure functions of the card's distance from the stage centre, so
 * they can be checked without a TV.
 */
class HeroGradientCarouselTest {

    private val halfWidth = 464f

    @Test
    fun `the centred card rests square, forward and at full scale`() {
        val transform = heroCardTransform(screenX = 0f, halfWidth = halfWidth)

        assertEquals(0f, transform.rotationY, 0.001f)
        // MIN_SCALE + SCALE_RANGE: the centre card is the largest on the ring.
        assertEquals(1.04f, transform.scale, 0.001f)
    }

    @Test
    fun `a card at the stage edge takes the full yaw and the floor scale`() {
        val right = heroCardTransform(screenX = halfWidth, halfWidth = halfWidth)
        val left = heroCardTransform(screenX = -halfWidth, halfWidth = halfWidth)

        assertEquals(-GradientSliderSpec.MaxRotation, right.rotationY, 0.001f)
        assertEquals(GradientSliderSpec.MaxRotation, left.rotationY, 0.001f)
        assertEquals(GradientSliderSpec.MinScale, right.scale, 0.001f)
    }

    @Test
    fun `cards past the edge keep the edge's transform instead of over-rotating`() {
        val far = heroCardTransform(screenX = halfWidth * 4f, halfWidth = halfWidth)

        assertEquals(-GradientSliderSpec.MaxRotation, far.rotationY, 0.001f)
        assertEquals(GradientSliderSpec.MinScale, far.scale, 0.001f)
    }

    @Test
    fun `the wrap is the source's positive modulo`() {
        assertEquals(90f, heroWrap(-10f, 100f), 0.001f)
        assertEquals(0f, heroWrap(200f, 100f), 0.001f)
        assertEquals(30f, heroWrap(330f, 300f), 0.001f)
        assertEquals(0f, heroWrap(42f, 0f), 0.001f)
    }

    @Test
    fun `a wrapped track chooses the nearest equivalent card`() {
        val track = 300f

        assertEquals(20f, heroWrapToNearest(320f, track), 0.001f)
        assertEquals(-20f, heroWrapToNearest(-20f, track), 0.001f)
        assertEquals(-40f, heroWrapToNearest(260f, track), 0.001f)
    }

    @Test
    fun `slots map back onto the pool in both directions`() {
        assertEquals(0, heroSlotIndex(0f, 5))
        assertEquals(4, heroSlotIndex(-1f, 5))
        assertEquals(1, heroSlotIndex(6f, 5))
        assertEquals(0, heroSlotIndex(0.4f, 5))
        assertEquals(1, heroSlotIndex(0.6f, 5))
    }

    @Test
    fun `a single poster has no ring to turn`() {
        assertEquals(0, heroSlotIndex(3f, 1))
        assertEquals(0, heroSlotIndex(-2f, 1))
    }

    @Test
    fun `scale falls as a card leaves the centre`() {
        val centre = heroCardTransform(0f, halfWidth)
        val midway = heroCardTransform(halfWidth / 2f, halfWidth)
        val edge = heroCardTransform(halfWidth, halfWidth)

        assertTrue(centre.scale > midway.scale)
        assertTrue(midway.scale > edge.scale)
    }
}
