package com.deseneplay.ui.tvx.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClarityPresetTest {

    @Test
    fun `fromKey maps known keys`() {
        assertEquals(ClarityPreset.OFF, ClarityPreset.fromKey("off"))
        assertEquals(ClarityPreset.SHARP, ClarityPreset.fromKey("sharp"))
        assertEquals(ClarityPreset.CAS, ClarityPreset.fromKey("cas"))
    }

    @Test
    fun `fromKey falls back to the device default for unknown keys`() {
        val expected = ClarityPreset.defaultForDevice()
        assertEquals(expected, ClarityPreset.fromKey(null))
        assertEquals(expected, ClarityPreset.fromKey("nonsense"))
    }

    @Test
    fun `budget amlogic sticks get the light preset`() {
        assertEquals(
            ClarityPreset.SHARP,
            ClarityPreset.defaultForDevice(hardware = "amlogic", socModel = "S805X2"),
        )
        assertEquals(
            ClarityPreset.SHARP,
            ClarityPreset.defaultForDevice(hardware = "rk3328", socModel = ""),
        )
        // The reference stick, with the fingerprint it really reports
        // (ro.hardware = amlogic, ro.soc.model = AMLS905D3): still Amlogic, so
        // the light pass.
        assertEquals(
            ClarityPreset.SHARP,
            ClarityPreset.defaultForDevice(hardware = "amlogic", socModel = "AMLS905D3"),
        )
    }

    @Test
    fun `other hardware gets the stronger preset`() {
        assertEquals(
            ClarityPreset.CAS,
            ClarityPreset.defaultForDevice(hardware = "qcom", socModel = "SM8350"),
        )
        assertEquals(
            ClarityPreset.CAS,
            ClarityPreset.defaultForDevice(hardware = "exynos", socModel = ""),
        )
    }

    @Test
    fun `sharpen kernel preserves brightness`() {
        val kernel = sharpenKernel(0.3f)
        val sum = listOf(-1f, 0f, 1f).sumOf { kernel.value(it).toDouble() }
        assertEquals(1.0, sum, 1e-6)
    }

    @Test
    fun `sharpen kernel boosts the centre and pulls the neighbours down`() {
        val kernel = sharpenKernel(0.25f)
        assertTrue(kernel.value(0f) > 1f)
        assertTrue(kernel.value(-1f) < 0f)
        assertEquals(kernel.value(-1f), kernel.value(1f), 1e-6f)
        assertEquals(-1f, kernel.domainStart(), 1e-6f)
        assertEquals(1f, kernel.domainEnd(), 1e-6f)
    }

    @Test
    fun `off builds no effect chain`() {
        assertTrue(clarityEffects(ClarityPreset.OFF).isEmpty())
    }

    @Test
    fun `presets with processing produce a chain`() {
        assertTrue(clarityEffects(ClarityPreset.SHARP).isNotEmpty())
        assertTrue(clarityEffects(ClarityPreset.CAS).isNotEmpty())
    }
}
