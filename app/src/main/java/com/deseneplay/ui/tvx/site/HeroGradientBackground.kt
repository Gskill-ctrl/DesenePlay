package com.deseneplay.ui.tvx.site

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalLightweightGraphics
import com.deseneplay.ui.design.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The reactive hero ground, ported from clementgrellier/gradientslider.
 *
 * The site swaps a full-screen `<canvas>` to the centred poster's two dominant
 * colours and drifts two soft radial gradients across it; this draws the same
 * two blobs into the billboard's own rounded box. The washes are lighter than
 * the site's (`0.46`/`0.34` alpha instead of `0.85`/`0.70`) and their radii are
 * pulled in from `0.75`/`0.65` of the stage's long side, because the source
 * sits on `#f6f7f9` while this hero sits on the app's dark surface: the poster's
 * colour has to tint the ground without costing the copy its contrast, and a
 * blob wider than this wide, short panel reads as a flat fill.
 */

/** The two colours the site's histogram keeps for one poster. */
@Immutable
data class HeroPalette(val primary: Color, val secondary: Color)

private const val HueBins = 36
private const val SaturationBins = 5
private const val ExtractionSize = 48

/**
 * How often the wash is redrawn while it drifts: 12 fps.
 *
 * The blobs orbit on a period of about 31 s (`time * 0.2` radians per second),
 * so the source's 30 fps moved them a fraction of a pixel per frame. At 12 fps
 * a step is a few pixels of an edgeless, low-alpha gradient, which the eye
 * still reads as continuous — and the frame budget goes to the posters.
 */
private const val DriftIntervalMs = 80L
private const val PrimaryWashAlpha = 0.46f
private const val SecondaryWashAlpha = 0.34f

/** `rgbToHsl` from the source; hue in degrees, saturation and lightness 0–1. */
internal data class Hsl(val h: Float, val s: Float, val l: Float)

internal fun rgbToHsl(r: Float, g: Float, b: Float): Hsl {
    val red = r / 255f
    val green = g / 255f
    val blue = b / 255f
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val lightness = (max + min) / 2f
    if (max == min) return Hsl(0f, 0f, lightness)

    val d = max - min
    val saturation = if (lightness > 0.5f) d / (2f - max - min) else d / (max + min)
    val hue = when (max) {
        red -> (green - blue) / d + if (green < blue) 6f else 0f
        green -> (blue - red) / d + 2f
        else -> (red - green) / d + 4f
    } / 6f
    return Hsl(hue * 360f, saturation, lightness)
}

/** `hslToRgb` from the source, returned as a Compose colour. */
internal fun hslToColor(h: Float, s: Float, l: Float): Color {
    var hue = ((h % 360f) + 360f) % 360f / 360f
    if (s == 0f) return Color(l, l, l)
    fun hue2rgb(p: Float, q: Float, tIn: Float): Float {
        var t = tIn
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        if (t < 1f / 6f) return p + (q - p) * 6f * t
        if (t < 1f / 2f) return q
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f
        return p
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    return Color(
        red = hue2rgb(p, q, hue + 1f / 3f),
        green = hue2rgb(p, q, hue),
        blue = hue2rgb(p, q, hue - 1f / 3f),
    )
}

/** `fallbackFromIndex`: a spread of hues when extraction cannot run. */
internal fun fallbackHeroPalette(seed: Int): HeroPalette {
    val hue = (((seed.toLong() * 37L) % 360L + 360L) % 360L).toFloat()
    return HeroPalette(
        primary = hslToColor(hue, 0.65f, 0.52f),
        secondary = hslToColor(hue, 0.65f, 0.72f),
    )
}

/**
 * `extractColors` from the source: a hue × saturation histogram, weighted by
 * saturation and mid-tone preference, keeping the strongest bin and the
 * strongest bin at least 25° away on the colour wheel.
 */
internal fun heroPaletteFromPixels(pixels: IntArray, seed: Int): HeroPalette {
    val bins = HueBins * SaturationBins
    val weight = FloatArray(bins)
    val redSum = FloatArray(bins)
    val greenSum = FloatArray(bins)
    val blueSum = FloatArray(bins)

    pixels.forEach { argb ->
        val alpha = ((argb ushr 24) and 0xFF) / 255f
        if (alpha < 0.05f) return@forEach
        val r = ((argb shr 16) and 0xFF).toFloat()
        val g = ((argb shr 8) and 0xFF).toFloat()
        val b = (argb and 0xFF).toFloat()
        val hsl = rgbToHsl(r, g, b)
        // Near-white, near-black and desaturated pixels say nothing about a poster.
        if (hsl.l < 0.1f || hsl.l > 0.92f || hsl.s < 0.08f) return@forEach

        val w = alpha * (hsl.s * hsl.s) * (1f - abs(hsl.l - 0.5f) * 0.6f)
        val hueBin = ((hsl.h / 360f) * HueBins).toInt().coerceIn(0, HueBins - 1)
        val satBin = (hsl.s * SaturationBins).toInt().coerceIn(0, SaturationBins - 1)
        val bin = hueBin * SaturationBins + satBin
        weight[bin] += w
        redSum[bin] += r * w
        greenSum[bin] += g * w
        blueSum[bin] += b * w
    }

    var primaryBin = -1
    var primaryWeight = 0f
    weight.forEachIndexed { index, w ->
        if (w > primaryWeight) {
            primaryWeight = w
            primaryBin = index
        }
    }
    if (primaryBin < 0 || primaryWeight <= 0f) return fallbackHeroPalette(seed)
    val primaryHue = (primaryBin / SaturationBins) * (360f / HueBins)

    var secondaryBin = -1
    var secondaryWeight = 0f
    weight.forEachIndexed { index, w ->
        if (w <= 0f) return@forEachIndexed
        val hue = (index / SaturationBins) * (360f / HueBins)
        val distance = min(abs(hue - primaryHue), 360f - abs(hue - primaryHue))
        if (distance >= 25f && w > secondaryWeight) {
            secondaryWeight = w
            secondaryBin = index
        }
    }

    fun average(bin: Int): Triple<Float, Float, Float> {
        val w = if (weight[bin] > 0f) weight[bin] else 1e-6f
        return Triple(redSum[bin] / w, greenSum[bin] / w, blueSum[bin] / w)
    }

    val primary = average(primaryBin)
    val primaryHsl = rgbToHsl(primary.first, primary.second, primary.third)
    val primarySaturation = (primaryHsl.s * 1.15f).coerceIn(0.45f, 1f)
    val second = if (secondaryBin >= 0 && secondaryWeight >= primaryWeight * 0.6f) {
        val colour = average(secondaryBin)
        val hsl = rgbToHsl(colour.first, colour.second, colour.third)
        hslToColor(hsl.h, (hsl.s * 1.05f).coerceIn(0.45f, 1f), 0.70f)
    } else {
        hslToColor(primaryHsl.h, primarySaturation, 0.70f)
    }
    return HeroPalette(
        // A touch lighter than the source's 0.50/0.72: on a dark ground these
        // are the colours that are actually seen, not the ones that are drawn.
        primary = hslToColor(primaryHsl.h, primarySaturation, 0.53f),
        secondary = second,
    )
}

/**
 * Decodes [imagePath] at thumbnail size through Coil (so the pixels match what
 * the ring already has cached) and reads its palette. Returns null when the
 * bitmap cannot be read; the caller keeps the index-based fallback.
 */
internal suspend fun extractHeroPalette(
    context: Context,
    imagePath: String,
    seed: Int,
): HeroPalette? = withContext(Dispatchers.IO) {
    val request = ImageRequest.Builder(context)
        .data(imagePath)
        .size(ExtractionSize)
        // Hardware bitmaps cannot be read back as pixels.
        .allowHardware(false)
        .build()
    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
    val drawable = (result as? SuccessResult)?.drawable ?: return@withContext null
    val bitmap: Bitmap = runCatching { drawable.toBitmap() }.getOrNull() ?: return@withContext null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    heroPaletteFromPixels(pixels, seed)
}

/** Palettes already read, keyed by poster path, shared by the billboard. */
@Composable
internal fun rememberHeroPaletteStore(): SnapshotStateMap<String, HeroPalette> =
    remember { mutableStateMapOf<String, HeroPalette>() }

/**
 * The palette for [imagePath], falling back to a hue spread from [seed] until
 * the bitmap has been read. Reading happens once per poster and is skipped for
 * a blank path.
 */
@Composable
internal fun rememberHeroPalette(
    imagePath: String,
    seed: Int,
    store: SnapshotStateMap<String, HeroPalette>,
): HeroPalette {
    val context = LocalContext.current
    val key = imagePath.ifBlank { "seed:$seed" }
    val cached = store[key]
    LaunchedEffect(key) {
        if (imagePath.isBlank() || store.containsKey(key)) return@LaunchedEffect
        extractHeroPalette(context, imagePath, seed)?.let { store[key] = it }
    }
    return cached ?: fallbackHeroPalette(seed)
}

/**
 * `drawBackground` from the source: the base fill, then two radial washes whose
 * centres orbit on the source's trigonometric paths. The site blurs the canvas
 * by 24 px and throttles to 30 fps; the blur is folded into the gradients' stops
 * (a `RenderEffect` per frame is not worth it on a TV) and the clock runs at
 * [DriftIntervalMs] — 12 fps — and stops entirely for reduced motion, the
 * lightweight-graphics setting (the default on budget sticks, see
 * [com.deseneplay.ui.design.DeviceCapability]) and anything the viewer cannot
 * see because the activity is not in the foreground.
 */
@Composable
fun ReactiveHeroGradient(palette: HeroPalette, modifier: Modifier = Modifier) {
    val reducedMotion = LocalReducedMotion.current
    val lightweight = LocalLightweightGraphics.current
    val base = Ds.colors.surface
    val primary by animateColorAsState(
        targetValue = palette.primary,
        animationSpec = tween(DsMotion.GradientMs, easing = DsMotion.EaseOut),
        label = "hero-gradient-primary",
    )
    val secondary by animateColorAsState(
        targetValue = palette.secondary,
        animationSpec = tween(DsMotion.GradientMs, easing = DsMotion.EaseOut),
        label = "hero-gradient-secondary",
    )

    val drift = !reducedMotion && !lightweight
    var time by remember { mutableStateOf(0f) }
    var resumed by remember { mutableStateOf(true) }
    // The clock starts with the composable, not with the loop: stopping for a
    // pause and starting again must not snap the wash back to its first frame.
    val startedAt = remember { SystemClock.elapsedRealtime() }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            resumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY,
                -> false

                else -> resumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // `withFrameNanos` paced this on every vsync and registered a frame
    // callback sixty times a second, which is what kept a stick rendering an
    // idle screen. A timer is cheaper and stops the app from ever going idle
    // only if nothing gates it, so the loop is keyed on the activity being
    // resumed: paused or stopped, no wakeups at all.
    LaunchedEffect(drift, resumed, startedAt) {
        if (!drift || !resumed) return@LaunchedEffect
        while (true) {
            delay(DriftIntervalMs)
            time = (SystemClock.elapsedRealtime() - startedAt) / 1000f
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = base)
        val w = size.width
        val h = size.height
        // `performance.now() * 0.0002` — milliseconds to the source's radians.
        val t = time * 0.2f
        val cx = w * 0.5f
        val cy = h * 0.5f
        val amplitude1 = min(w, h) * 0.35f
        val amplitude2 = min(w, h) * 0.28f

        val x1 = cx + cos(t) * amplitude1
        val y1 = cy + sin(t * 0.8f) * amplitude1 * 0.4f
        val x2 = cx + cos(-t * 0.9f + 1.2f) * amplitude2
        val y2 = cy + sin(-t * 0.7f + 0.7f) * amplitude2 * 0.5f
        val radius1 = max(w, h) * 0.62f
        val radius2 = max(w, h) * 0.54f

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to primary.copy(alpha = PrimaryWashAlpha),
                    0.55f to primary.copy(alpha = PrimaryWashAlpha * 0.34f),
                    1f to Color.Transparent,
                ),
                center = Offset(x1, y1),
                radius = radius1,
            ),
            radius = radius1,
            center = Offset(x1, y1),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to secondary.copy(alpha = SecondaryWashAlpha),
                    0.55f to secondary.copy(alpha = SecondaryWashAlpha * 0.34f),
                    1f to Color.Transparent,
                ),
                center = Offset(x2, y2),
                radius = radius2,
            ),
            radius = radius2,
            center = Offset(x2, y2),
        )
        // The site's stage has no copy over the canvas; this billboard does. A
        // light poster would otherwise put the white title on a light ground,
        // so the left column keeps the hero's own dark surface and the wash is
        // left to do its work under the posters.
        drawRect(
            brush = Brush.horizontalGradient(
                0f to base.copy(alpha = 0.86f),
                0.40f to base.copy(alpha = 0.62f),
                0.68f to Color.Transparent,
                startX = 0f,
                endX = w,
            ),
        )
    }
}
