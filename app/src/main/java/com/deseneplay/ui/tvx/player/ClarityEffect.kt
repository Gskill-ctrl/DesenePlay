@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.deseneplay.ui.tvx.player

import android.os.Build
import androidx.media3.common.Effect
import androidx.media3.effect.ConvolutionFunction1D
import androidx.media3.effect.SeparableConvolution
import com.deseneplay.ui.design.DeviceCapability

/**
 * Clarity presets for the 10-foot player.
 *
 * The catalog is 480p animation upscaled by the TV's display pipeline, which
 * bilinear-blurs ink lines. A separable sharpening kernel runs in ~5 texture
 * taps per pixel in the GL pipeline Media3 already uses for the TextureView, so
 * it costs far less than a neural upscaler and cannot thermally throttle an
 * Amlogic SoC.
 *
 * Media3 1.4.1 ships no contrast-adaptive sharpening effect, so [CAS] carries
 * its own: [CasEffect] is a hand-written [androidx.media3.effect.BaseGlShaderProgram]
 * running AMD's FidelityFX CAS algorithm
 * (`app/src/main/assets/shaders/cas_fragment_es2.glsl`) — five taps, one pass,
 * strength derived per pixel from the local headroom. [SHARP] stays the cheaper
 * separable kernel for the budget SoCs [defaultForDevice] picks, where the
 * adaptive pass costs more than it returns.
 *
 * Neither preset scales: Media3 hands the effect the decoded frame at source
 * size and the display pipeline does the upscale afterwards, which keeps the
 * GL cost at 1:1 and out of the thermal budget of a TV stick.
 */
enum class ClarityPreset(val key: String, val label: String, val subtitle: String) {
    OFF(
        key = "off",
        label = "Fără",
        subtitle = "Imaginea TV-ului, fără procesare",
    ),
    SHARP(
        key = "sharp",
        label = "Claritate",
        subtitle = "Contururi curate, cost GPU minim",
    ),
    CAS(
        key = "cas",
        label = "Claritate maximă",
        subtitle = "Contururi accentuate, pentru ecrane mari",
    ),
    ;

    companion object {
        fun fromKey(key: String?): ClarityPreset =
            entries.firstOrNull { it.key == key } ?: defaultForCurrentDevice()

        /**
         * The default this device actually gets, QA budget-tier override
         * included. [defaultForDevice] stays a pure SoC question; this is the
         * one the app asks at start-up.
         */
        fun defaultForCurrentDevice(): ClarityPreset =
            if (DeviceCapability.isBudgetDevice()) SHARP else CAS

        /**
         * Budget Android TV sticks gain little from the stronger pass and lose
         * headroom; the flagship sticks can afford it. The hardware list is
         * [DeviceCapability]'s, shared with the UI's heavy-effect default.
         */
        fun defaultForDevice(
            hardware: String = Build.HARDWARE.orEmpty(),
            socModel: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Build.SOC_MODEL.orEmpty()
            } else {
                ""
            },
        ): ClarityPreset = if (DeviceCapability.isBudgetSoC(hardware, socModel)) SHARP else CAS
    }
}

/**
 * Separable sharpening kernel.
 *
 * `centre` boosts the pixel, its two neighbours on the axis are pulled down by
 * `amount`, which restores the high-frequency edges a bilinear upscale smears.
 * The kernel sums to 1 so overall brightness stays put.
 */
internal fun sharpenKernel(amount: Float): ConvolutionFunction1D =
    object : ConvolutionFunction1D {
        override fun domainStart(): Float = -1f
        override fun domainEnd(): Float = 1f
        override fun value(x: Float): Float = when {
            x == 0f -> 1f + 2f * amount
            else -> -amount
        }
    }

/**
 * Builds the effect chain for [preset]. Empty list = no GL pass at all, which
 * leaves the decoder on the cheapest path.
 */
/**
 * FidelityFX's sharpness runs 0 to 1. The handoff recommends 0.4 for weak
 * Mali-class GPUs, but those devices are steered to [ClarityPreset.SHARP] by
 * [ClarityPreset.defaultForDevice], so the adaptive pass runs at the middle of
 * the range instead of the bottom of it.
 */
private const val CAS_SHARPNESS = 0.5f

fun clarityEffects(preset: ClarityPreset): List<Effect> = when (preset) {
    ClarityPreset.OFF -> emptyList()
    ClarityPreset.SHARP -> listOf(SharpenEffect(amount = 0.22f))
    ClarityPreset.CAS -> listOf(CasEffect(sharpness = CAS_SHARPNESS))
}

/**
 * Three-tap sharpen, run once per axis by [SeparableConvolution].
 *
 * The no-arg superclass constructor keeps scale at 1: `SeparableConvolution(a, b)`
 * takes horizontal/vertical *scale factors*, not the kernel domain, and passing
 * the domain there collapses the output size to zero.
 */
private class SharpenEffect(amount: Float) : SeparableConvolution() {
    private val kernel = sharpenKernel(amount)

    override fun getConvolution(presentationTimeUs: Long): ConvolutionFunction1D = kernel
}
