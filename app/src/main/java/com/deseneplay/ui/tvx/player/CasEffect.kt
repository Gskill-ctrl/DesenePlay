@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.deseneplay.ui.tvx.player

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Contrast Adaptive Sharpening — AMD's FidelityFX CAS, non-scaling filter.
 *
 * One pass, five taps, same input and output size: the non-scaling form, which
 * is the one this pipeline wants — Media3 never resamples the frame here, the
 * display does the upscale. CAS derives its weight from how much headroom the
 * local neighbourhood has before it clips, so flat fills and gradients come out
 * untouched while real edges gain contrast. A fixed unsharp mask cannot make
 * that distinction and rings around ink lines; this does not.
 *
 * The kernel is `shaders/cas_fragment_es2.glsl`; the vertex stage is Media3's
 * own, and both resolve from the APK's merged assets.
 */
class CasEffect(
    /** 0 is the calm setting, 1 the strongest; matches FidelityFX `sharpness`. */
    private val sharpness: Float = 1f,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        CasShaderProgram(context, peakOf(sharpness))

    private companion object {
        /**
         * FidelityFX maps sharpness onto the kernel's peak weight as
         * `-1 / lerp(8, 5, sat(sharpness))`, i.e. -0.125 at 0 and -0.2 at 1.
         */
        fun peakOf(sharpness: Float): Float =
            -1f / (8f - 3f * sharpness.coerceIn(0f, 1f))
    }
}

/**
 * The GL program behind [CasEffect].
 *
 * [BaseGlShaderProgram] owns the frame plumbing — output texture pool, framebuffer
 * binding, viewport and listener callbacks — so this only compiles the program,
 * feeds it the texel size on configure, and draws the full-screen quad.
 *
 * Uses Media3's own ES 2 vertex shader so the incoming `vTexSamplingCoord`
 * varying matches what the pipeline emits; only the fragment stage is ours.
 */
private class CasShaderProgram(
    context: Context,
    peak: Float,
) : BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ true, /* texturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null

    init {
        try {
            glProgram = GlProgram(context, VERTEX_SHADER_PATH, FRAGMENT_SHADER_PATH).also {
                try {
                    it.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), 4)
                    it.setFloatsUniform("uTransformationMatrix", GlUtil.create4x4IdentityMatrix())
                    it.setFloatsUniform("uTexTransformationMatrix", GlUtil.create4x4IdentityMatrix())
                    it.setFloatUniform("uPeak", peak)
                } catch (e: GlUtil.GlException) {
                    it.delete()
                    throw VideoFrameProcessingException(e)
                }
            }
        } catch (e: Exception) {
            // GlProgram creation itself can throw IOException or GlUtil.GlException.
            // Whatever went wrong, ensure no OpenGL objects leak.
            try { glProgram?.delete() } catch (_: Exception) {}
            if (e is VideoFrameProcessingException) throw e
            throw VideoFrameProcessingException(e)
        }
    }

    private fun withProgram(block: GlProgram.() -> Unit) {
        val p = glProgram ?: throw IllegalStateException("CasShaderProgram not initialized")
        p.block()
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        try {
            withProgram {
                use()
                setFloatsUniform(
                    "uTexelSize",
                    floatArrayOf(1f / inputWidth, 1f / inputHeight),
                )
            }
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        // Sharpen in place: CAS's non-scaling path assumes 1:1 sampling, and
        // the display pipeline does the upscale after this stage.
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(texId: Int, presentationTimeUs: Long) {
        try {
            withProgram {
                use()
                setSamplerTexIdUniform("uTexSampler", texId, 0)
                bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            }
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        try {
            // Programs are created per effect instance and setVideoEffects can be
            // called again when the preset changes; without this the program and
            // its shader objects outlive the player.
            glProgram?.delete()
            glProgram = null
        } finally {
            super.release()
        }
    }

    private companion object {
        const val VERTEX_SHADER_PATH = "shaders/vertex_shader_transformation_es2.glsl"
        const val FRAGMENT_SHADER_PATH = "shaders/cas_fragment_es2.glsl"
    }
}
