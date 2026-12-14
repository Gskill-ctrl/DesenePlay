package com.deseneplay.ui.design

import android.os.Build
import com.deseneplay.BuildConfig

/**
 * What this device can afford, decided once from the SoC.
 *
 * The 10-foot build ships to sticks. The reference device for this app is the
 * Chromecast with Google TV: an Amlogic S905D3 — `ro.hardware` amlogic, `ro.soc.model`
 * AMLS905D3 — four Cortex-A55 cores (`midr_el1` 0x411fd050), 2 GB of
 * RAM, a 32-bit zygote and a GPU that is a fraction of any phone's, drawing a
 * 1920x1080 canvas at 320 dpi. On that hardware a full-screen gradient that
 * repaints thirty times a second while nothing on screen is changing is not a
 * flourish, it is the whole frame budget.
 *
 * Two settings need the same answer — the player's clarity preset and the UI's
 * heavy effects — so the fingerprint list lives here rather than being written
 * twice and drifting apart.
 */
object DeviceCapability {

    /**
     * SoC families whose GPU and small cores cannot afford per-frame work.
     * Matched against `Build.HARDWARE` and `Build.SOC_MODEL` together, because
     * a stick reports one, the other, or both depending on the vendor.
     */
    private val BudgetParts = listOf("amlogic", "s905", "s805", "rk3328", "sun50", "allwinner")

    /**
     * The system property a QA run sets to force the budget tier on a device
     * whose SoC matches nothing above — every emulator, which reports
     * `ro.hardware = ranchu`.
     *
     * ```
     * adb shell setprop debug.deseneplay.budget_tier 1
     * adb shell am force-stop com.deseneplay
     * ```
     *
     * `0` forces the flagship tier, so the negative case is testable on the
     * reference stick as well. Unset means "ask the SoC".
     */
    const val BUDGET_OVERRIDE_PROPERTY = "debug.deseneplay.budget_tier"

    fun isBudgetSoC(hardware: String, socModel: String): Boolean {
        val fingerprint = "$hardware $socModel".lowercase()
        return BudgetParts.any { fingerprint.contains(it) }
    }

    /**
     * The tier, with the QA override resolved.
     *
     * An override is honoured only in a debug build. A release build ignores it
     * entirely, so a property left behind on a device someone set up by hand
     * cannot reach a user: the override can never ship by accident. Without an
     * override the classification is the SoC fingerprint, unchanged.
     *
     * @param forced the override's value, or null when nothing is set.
     */
    fun resolveBudgetTier(
        forced: Boolean?,
        hardware: String,
        socModel: String,
        debugBuild: Boolean,
    ): Boolean = if (debugBuild && forced != null) forced else isBudgetSoC(hardware, socModel)

    /** True when this device should take the lightweight path. */
    fun isBudgetDevice(): Boolean = resolveBudgetTier(
        forced = forcedTier(),
        hardware = Build.HARDWARE.orEmpty(),
        socModel = socModel(),
        debugBuild = BuildConfig.DEBUG,
    )

    fun isBudgetSoC(): Boolean = isBudgetSoC(Build.HARDWARE.orEmpty(), socModel())

    /**
     * The stored preference wins; only "never chosen" falls through to the
     * device. Without this, a setting written for sticks ships switched off on
     * the phone and switched *on* on the stick, which is backwards.
     */
    fun resolveLightweightGraphics(stored: Boolean?, budgetSoC: Boolean): Boolean =
        stored ?: budgetSoC

    /** Heavy effects start switched off on budget hardware. */
    fun defaultsToLightweightGraphics(): Boolean = isBudgetDevice()

    /**
     * The QA override, or null.
     *
     * Read through `android.os.SystemProperties`, which is a platform-internal
     * class: the reflection can fail on a locked-down build, and a failure
     * means "no override" rather than an error. Release builds never read it.
     */
    internal fun forcedTier(): Boolean? {
        if (!BuildConfig.DEBUG) return null
        return runCatching {
            val properties = Class.forName("android.os.SystemProperties")
            val get = properties.getMethod("get", String::class.java)
            when ((get.invoke(null, BUDGET_OVERRIDE_PROPERTY) as? String)?.trim()?.lowercase()) {
                null, "" -> null
                "1", "true", "on", "yes" -> true
                "0", "false", "off", "no" -> false
                else -> null
            }
        }.getOrNull()
    }

    private fun socModel(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""
}
