package com.deseneplay.ui.design

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The device tier behind the heavy-effects default.
 *
 * The strings are the ones real sticks report; the no-argument overloads read
 * `Build`, so they are not exercised here.
 */
class DeviceCapabilityTest {

    @Test
    fun `the reference stick is budget`() {
        // The stick this build is measured on, read from the device: ro.hardware
        // = amlogic, ro.soc.model = AMLS905D3. `Build.HARDWARE` is not the board
        // name, so the pair below is the one that actually reaches production.
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "amlogic", socModel = "AMLS905D3"))
        // Other sticks in the same family, matched on the SoC substring alone.
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "sabrina", socModel = "S905X4"))
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "amlogic", socModel = "S805X2"))
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "rk3328", socModel = ""))
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "sun50i", socModel = ""))
    }

    @Test
    fun `flagship silicon is not budget`() {
        assertFalse(DeviceCapability.isBudgetSoC(hardware = "qcom", socModel = "SM8350"))
        assertFalse(DeviceCapability.isBudgetSoC(hardware = "exynos", socModel = ""))
        assertFalse(DeviceCapability.isBudgetSoC(hardware = "tensor", socModel = "G3"))
        assertFalse(DeviceCapability.isBudgetSoC(hardware = "", socModel = ""))
    }

    @Test
    fun `the fingerprint matches either field and ignores case`() {
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "Amlogic", socModel = ""))
        assertTrue(DeviceCapability.isBudgetSoC(hardware = "", socModel = "Amlogic S905X4"))
    }

    @Test
    fun `an explicit choice beats the device`() {
        // A viewer who turned the effects on keeps them on a stick, and one who
        // turned them off on a flagship is not overridden by the tier.
        assertTrue(DeviceCapability.resolveLightweightGraphics(stored = true, budgetSoC = false))
        assertFalse(DeviceCapability.resolveLightweightGraphics(stored = false, budgetSoC = true))
    }

    @Test
    fun `no stored choice falls through to the device`() {
        assertTrue(DeviceCapability.resolveLightweightGraphics(stored = null, budgetSoC = true))
        assertFalse(DeviceCapability.resolveLightweightGraphics(stored = null, budgetSoC = false))
    }

    // ── QA budget-tier override ───────────────────────────────────────────────

    @Test
    fun `no override leaves the classification alone`() {
        // An emulator reports ro.hardware = ranchu, so it is flagship unless
        // someone asks for the budget path.
        assertFalse(
            DeviceCapability.resolveBudgetTier(
                forced = null,
                hardware = "ranchu",
                socModel = "",
                debugBuild = true,
            ),
        )
        assertTrue(
            DeviceCapability.resolveBudgetTier(
                forced = null,
                hardware = "amlogic",
                socModel = "AMLS905D3",
                debugBuild = true,
            ),
        )
    }

    @Test
    fun `the override on makes any device budget`() {
        assertTrue(
            DeviceCapability.resolveBudgetTier(
                forced = true,
                hardware = "ranchu",
                socModel = "",
                debugBuild = true,
            ),
        )
    }

    @Test
    fun `the override off takes the budget path away`() {
        assertFalse(
            DeviceCapability.resolveBudgetTier(
                forced = false,
                hardware = "amlogic",
                socModel = "AMLS905D3",
                debugBuild = true,
            ),
        )
    }

    @Test
    fun `a release build ignores the override`() {
        // The override is a QA capability: a property left set on a device must
        // not change what a shipped build renders.
        assertFalse(
            DeviceCapability.resolveBudgetTier(
                forced = true,
                hardware = "qcom",
                socModel = "SM8350",
                debugBuild = false,
            ),
        )
        assertTrue(
            DeviceCapability.resolveBudgetTier(
                forced = false,
                hardware = "amlogic",
                socModel = "S905X4",
                debugBuild = false,
            ),
        )
    }
}
