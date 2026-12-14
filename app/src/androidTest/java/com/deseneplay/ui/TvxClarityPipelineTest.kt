package com.deseneplay.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.os.SystemClock
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.GlUtil
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.ui.tvx.player.ClarityPreset
import com.deseneplay.ui.tvx.player.clarityEffects
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.round
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives every clarity preset through the real GL pipeline.
 *
 * The TV player renders into a [TextureView] and attaches the preset with
 * `setVideoEffects`, so this builds the same pair against the bundled fixture
 * and checks three things per preset: the effect chain does not raise a player
 * error (the shader compiled and the program ran), playback advances, and a
 * frame with actual picture in it reaches the view — a shader that samples the
 * wrong coordinates, or a wrong vertex attribute stride, comes back blank.
 *
 * The second test goes further and measures pixels: the production CAS program,
 * rendered offscreen at source resolution over a cartoon-style pattern, must
 * widen an ink edge and leave flat fills untouched. Rendering a frame is not the
 * same as sharpening it, and the shader's highlight term deliberately departs
 * from AMD's reference, so this pins what the effect actually does.
 *
 * The emulator renders GL in software, so this proves correctness, not speed.
 * Frame cost on real hardware is measured by the `TvxPerf` dropped-frame log in
 * the TV player.
 */
@RunWith(AndroidJUnit4::class)
class TvxClarityPipelineTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyClarityPreset_decodesFramesThroughTheGlPipeline() {
        val failures = mutableListOf<String>()
        ClarityPreset.entries.forEach { preset ->
            val sample = playFixture(preset)
            when {
                sample.error != null ->
                    failures += "${preset.key}: player error: ${sample.error}"

                sample.positionMs <= 0L ->
                    failures += "${preset.key}: playback never advanced"

                sample.lumaRange <= 8 ->
                    failures += "${preset.key}: frames arrived blank (luma range ${sample.lumaRange})"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /**
     * One ink stroke on flat fills, sampled through the real CAS program.
     *
     * CAS derives its weight from the neighbourhood's headroom, so a flat fill
     * has `weight * 4 * centre + centre == centre * (4 * weight + 1)` and must
     * come back bit-identical; a step edge has headroom only on the side that can
     * still move, so the ink darkens and the fill beside it brightens. A shader
     * that did nothing, blurred, or dropped the wrong tap fails the second half.
     *
     * The highlight band pins the departure from AMD's reference. At a dark-on-
     * mid edge both `min(darkest, 1 - brightest)` and the wrong `min(darkest,
     * 2 - brightest)` reduce to `darkest`, so the ink stroke alone cannot see the
     * difference; beside a near-white fill the wrong term stops binding and the
     * dim side is dragged towards the light one. Hence the tight bound there.
     */
    @Test
    fun cas_steepensInkEdges_whileFlatFillsPassThroughUntouched() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(
            "the OFF preset must be the empty chain, so the source frame stands in for it",
            clarityEffects(ClarityPreset.OFF).isEmpty(),
        )

        val source = cartoonEdgePattern()
        val rendered = renderThroughClarity(context, source)

        val srcLeft = luma(source.getPixel(FLAT_LEFT_X, MID_Y))
        val srcRight = luma(source.getPixel(FLAT_RIGHT_X, MID_Y))
        val casLeft = luma(pixelAt(rendered, FLAT_LEFT_X, MID_Y))
        val casRight = luma(pixelAt(rendered, FLAT_RIGHT_X, MID_Y))
        val srcEdge = abs(luma(source.getPixel(INK_X + 1, MID_Y)) - luma(source.getPixel(INK_X, MID_Y)))
        val casEdge = abs(luma(pixelAt(rendered, INK_X + 1, MID_Y)) - luma(pixelAt(rendered, INK_X, MID_Y)))
        val srcDim = luma(source.getPixel(HIGHLIGHT_X - 1, HIGHLIGHT_Y))
        val casDim = luma(pixelAt(rendered, HIGHLIGHT_X - 1, HIGHLIGHT_Y))

        assertTrue(
            "the left flat fill must pass through: ${round(casLeft)} vs ${round(srcLeft)}",
            abs(casLeft - srcLeft) <= FLAT_TOLERANCE,
        )
        assertTrue(
            "the right flat fill must pass through: ${round(casRight)} vs ${round(srcRight)}",
            abs(casRight - srcRight) <= FLAT_TOLERANCE,
        )
        assertTrue(
            "CAS must widen the ink edge beyond the source's: ${round(casEdge)} vs ${round(srcEdge)}",
            casEdge - srcEdge >= EDGE_GAIN,
        )
        assertTrue(
            "the dim side of a near-white edge must keep its headroom: ${round(casDim)} vs ${round(srcDim)}",
            abs(casDim - srcDim) <= HIGHLIGHT_TOLERANCE,
        )
    }

    private data class Sample(
        val positionMs: Long,
        val lumaRange: Int,
        val error: String?,
    )

    private fun playFixture(preset: ClarityPreset): Sample {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val activity = composeRule.activity
        var player: ExoPlayer? = null
        var texture: TextureView? = null
        var error: String? = null

        composeRule.runOnIdle {
            val view = TextureView(activity)
            activity.setContentView(view)
            player = ExoPlayer.Builder(context).build().apply {
                addListener(object : Player.Listener {
                    override fun onPlayerError(playerError: PlaybackException) {
                        error = "${playerError.errorCodeName}: ${playerError.message}"
                    }
                })
                setVideoTextureView(view)
                setVideoEffects(clarityEffects(preset))
                setMediaItem(MediaItem.fromUri(FIXTURE_URI))
                prepare()
                playWhenReady = true
            }
            texture = view
        }

        var positionMs = 0L
        val deadline = SystemClock.uptimeMillis() + 25_000L
        while (SystemClock.uptimeMillis() < deadline && error == null && positionMs < 1_000L) {
            composeRule.runOnIdle { positionMs = player?.currentPosition ?: 0L }
            SystemClock.sleep(200L)
        }

        var lumaRange = 0
        if (error == null && positionMs > 0L) {
            var frame: Bitmap? = null
            composeRule.runOnIdle { frame = texture?.getBitmap(160, 90) }
            lumaRange = frame?.let(::lumaRangeOf) ?: 0
        }

        // Snapshot before teardown: release() reports renderer-release timeouts as
        // player errors, which on a software-GL emulator says nothing about the shader.
        val sample = Sample(positionMs = positionMs, lumaRange = lumaRange, error = error)
        composeRule.runOnIdle {
            player?.release()
            player = null
        }
        return sample
    }

    /** Spread between the darkest and brightest sampled pixel, 0–255. */
    private fun lumaRangeOf(bitmap: Bitmap): Int {
        var min = 255f
        var max = 0f
        for (y in 0 until bitmap.height step 3) {
            for (x in 0 until bitmap.width step 3) {
                val luma = luma(bitmap.getPixel(x, y))
                if (luma < min) min = luma
                if (luma > max) max = luma
            }
        }
        return (max - min).toInt()
    }

    /**
     * 64×64: cream fill, one dark ink stroke, ochre fill, plus a grey/near-white
     * band. Every sampled row sits in a region that is constant along its
     * mirrored row too, so the bottom-up GL readback needs no flip.
     */
    private fun cartoonEdgePattern(): Bitmap {
        val pixels = IntArray(PATTERN_SIZE * PATTERN_SIZE)
        for (y in 0 until PATTERN_SIZE) {
            for (x in 0 until PATTERN_SIZE) {
                pixels[y * PATTERN_SIZE + x] = when {
                    y in HIGHLIGHT_BAND ->
                        if (x < HIGHLIGHT_X) Color.rgb(150, 150, 150) else Color.rgb(250, 250, 250)

                    x == INK_X -> Color.rgb(16, 16, 16)
                    x < INK_X -> Color.rgb(240, 236, 224)
                    else -> Color.rgb(230, 200, 80)
                }
            }
        }
        return Bitmap.createBitmap(pixels, PATTERN_SIZE, PATTERN_SIZE, Bitmap.Config.ARGB_8888)
    }

    /**
     * The CAS preset's own shader program, drawn over [source] at source size.
     * Nearest sampling keeps every tap on a texel centre, so the only thing that
     * moves between input and output is the shader itself.
     */
    private fun renderThroughClarity(context: Context, source: Bitmap): ByteBuffer {
        val display = GlUtil.getDefaultEglDisplay()
        val eglContext = GlUtil.createEglContext(display)
        GlUtil.createFocusedPlaceholderEglSurface(eglContext, display)
        val width = source.width
        val height = source.height
        val program = (clarityEffects(ClarityPreset.CAS).single() as GlEffect)
            .toGlShaderProgram(context, /* useHdr= */ false)
        var inputTexture = 0
        var output: GlTextureInfo? = null
        try {
            inputTexture = GlUtil.createTexture(source)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputTexture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val outputTexture = GlUtil.createTexture(width, height, false)
            val outputFramebuffer = GlUtil.createFboForTexture(outputTexture)
            output = GlTextureInfo(outputTexture, outputFramebuffer, GlTextureInfo.UNSET.rboId, width, height)
            GlUtil.focusFramebufferUsingCurrentContext(outputFramebuffer, width, height)

            val shader = program as BaseGlShaderProgram
            shader.configure(width, height)
            shader.drawFrame(inputTexture, 0L)
            GLES20.glFinish()
            GlUtil.checkGlError()

            val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            GlUtil.checkGlError()
            return pixels
        } finally {
            runCatching { program.release() }
            output?.let { textureInfo -> runCatching { textureInfo.release() } }
            if (inputTexture != 0) runCatching { GlUtil.deleteTexture(inputTexture) }
            runCatching { GlUtil.destroyEglContext(display, eglContext) }
        }
    }

    private fun pixelAt(pixels: ByteBuffer, x: Int, y: Int): IntArray {
        val index = (y * PATTERN_SIZE + x) * 4
        return intArrayOf(
            pixels.get(index).toInt() and 0xFF,
            pixels.get(index + 1).toInt() and 0xFF,
            pixels.get(index + 2).toInt() and 0xFF,
        )
    }

    private fun luma(pixel: Int): Float =
        luma(intArrayOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel)))

    private fun luma(rgb: IntArray): Float =
        0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]

    private companion object {
        const val FIXTURE_URI = "asset:///qa-playback-fixture.mp4"

        const val PATTERN_SIZE = 64
        const val INK_X = 32
        const val FLAT_LEFT_X = 8
        const val FLAT_RIGHT_X = 56
        const val MID_Y = 56

        /** Rows 24–39 mirror onto themselves, so a flipped readback still samples it. */
        val HIGHLIGHT_BAND = 24..39
        const val HIGHLIGHT_X = 34
        const val HIGHLIGHT_Y = 32

        /** Flat fills are identity up to 8-bit rounding. */
        const val FLAT_TOLERANCE = 2f

        /** The preset gains ~26/255 across the ink edge; demand a third of it. */
        const val EDGE_GAIN = 8f

        /** The reference term moves the dim side 2/255 here; the wrong one moves 23. */
        const val HIGHLIGHT_TOLERANCE = 6f
    }
}
