package com.deseneplay.ui.tvx.site

import org.junit.Assert.assertEquals
import org.junit.Test

class SiteMotionPolicyTest {
    @Test
    fun `site card animations stop when reduced motion is enabled`() {
        assertEquals(0, siteFocusAnimationDurationMs(reducedMotion = true, durationMs = 180))
    }

    @Test
    fun `site card animations retain their duration when motion is enabled`() {
        assertEquals(180, siteFocusAnimationDurationMs(reducedMotion = false, durationMs = 180))
    }
}
