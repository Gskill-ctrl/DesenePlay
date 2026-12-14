package com.deseneplay.ui.tvx.site

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalLightweightGraphics
import com.deseneplay.ui.design.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The hero's 3D poster carousel, ported from clementgrellier/gradientslider
 * (`script.js`, `styles.css`) to Compose.
 *
 * The site's constants are kept in their own units and re-expressed in dp/px at
 * the call site: a card's yaw and scale are functions of its distance from the
 * stage centre, and the whole track wraps, so a poster leaving one edge
 * re-enters from the other. A turn settles on the nearest slot, so the
 * billboard's copy always describes the poster at the centre.
 *
 * Three adaptations to this screen, none of which change the maths:
 *  - the site drives the ring with a mouse wheel and a pointer drag; this is a
 *    TV, so nothing on the ring takes input and "Surprinde-mă" turns it. A
 *    focus row over an endless track cannot work: a peer that takes focus is
 *    re-centred, which puts a fresh peer to its right, so the d-pad could
 *    never leave the ring and the gold circle beside it was unreachable;
 *  - the site measures `norm` against half the viewport; here it is half the
 *    carousel slot the hero gives it;
 *  - the site's `filter: blur()` on far cards is dropped (a RenderEffect per
 *    card is not worth it at 1080p);
 *  - Compose's `graphicsLayer` exposes no `translationZ`, so the source's `tz`
 *    (140 px toward the viewer at the stage centre) is folded into the scale
 *    range instead: 0.90–1.04 here rather than the source's 0.92–1.02, which is
 *    what the same card looks like at either end once `tz` has grown the centre
 *    card by perspective.
 */
internal object GradientSliderSpec {
    /** `MAX_ROTATION: 28` — `rotateY(${-norm * 28}deg)`. */
    const val MaxRotation = 28f

    /**
     * `MIN_SCALE` / `SCALE_RANGE`: the source's `.92 + (1 - |norm|) * .1`, with
     * the range widened to carry the `tz` lift the graphics layer cannot apply.
     */
    const val MinScale = 0.90f
    const val ScaleRange = 0.14f

    /** `GAP: 28` between two 4:5 cards. */
    val Gap = 28.dp

    /**
     * `--perspective: 1800px` against the site's 374 px card is 4.8 card widths
     * of camera distance. Expressed per card, the foreshortening survives a
     * change of density or card size.
     */
    const val CameraInCardWidths = 4.8f

    /** `transform-origin: 90% center` on the cards. */
    const val TransformOriginX = 0.9f

    /** The hero slot: the site's `min(26vw, 360px)`, fitted to this billboard. */
    val CardWidth = 240.dp
    val CardHeight = 300.dp

    /** Cards composed around the active one: two either side, the rest clips. */
    const val Window = 5
}

/** One card's share of the source's `computeTransformComponents`. */
internal data class HeroCardTransform(
    val rotationY: Float,
    val scale: Float,
)

/**
 * `computeTransformComponents` for a card sitting [screenX] px from the stage
 * centre. `norm` is clamped to ±1, so a card past the edge keeps the edge's
 * yaw rather than over-rotating.
 */
internal fun heroCardTransform(screenX: Float, halfWidth: Float): HeroCardTransform {
    if (halfWidth <= 0f) {
        return HeroCardTransform(0f, GradientSliderSpec.MinScale + GradientSliderSpec.ScaleRange)
    }
    val norm = (screenX / halfWidth).coerceIn(-1f, 1f)
    val inv = 1f - abs(norm)
    return HeroCardTransform(
        rotationY = -norm * GradientSliderSpec.MaxRotation,
        scale = GradientSliderSpec.MinScale + inv * GradientSliderSpec.ScaleRange,
    )
}

/** The source's `mod()`: a positive remainder, so a wrapped track never jumps. */
internal fun heroWrap(position: Float, track: Float): Float {
    if (track <= 0f) return 0f
    return ((position % track) + track) % track
}

/** The wrapped equivalent of [position] nearest the centre, in `(-track/2, track/2]`. */
internal fun heroWrapToNearest(position: Float, track: Float): Float {
    if (track <= 0f) return 0f
    val half = track / 2f
    var wrapped = heroWrap(position, track)
    if (wrapped > half) wrapped -= track
    return wrapped
}

/** The card index the ring is showing at [slot] positions. */
internal fun heroSlotIndex(slot: Float, count: Int): Int {
    if (count <= 0) return 0
    val rounded = round(slot).toInt()
    return ((rounded % count) + count) % count
}

/**
 * Asks a [HeroGradientCarousel] to turn, from the hero's "Surprinde-mă" CTA and
 * from the focused card's d-pad.
 */
@Stable
class HeroCarouselController {
    internal var requests by mutableStateOf(0)

    /** Turn the ring by [steps] cards; negative turns back. */
    fun turn(steps: Int = 1) {
        requests += steps
    }
}

/**
 * The gradientslider ring over [shows], starting on [startIndex].
 *
 * [onActiveChange] fires whenever the poster nearest the centre changes, so the
 * billboard's title, metadata and reactive ground follow the ring rather than
 * the other way round.
 */
@Composable
fun HeroGradientCarousel(
    shows: List<Show>,
    startIndex: Int,
    controller: HeroCarouselController,
    modifier: Modifier = Modifier,
    onActiveChange: (Show) -> Unit,
) {
    if (shows.isEmpty()) return
    val count = shows.size
    val density = LocalDensity.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    val stepPx = with(density) { (GradientSliderSpec.CardWidth + GradientSliderSpec.Gap).toPx() }
    val trackPx = stepPx * count
    val cameraPx = with(density) {
        GradientSliderSpec.CardWidth.toPx() * GradientSliderSpec.CameraInCardWidths
    }

    // Wrapped into [0, track), like SCROLL_X on the site: the ring is endless.
    val scroll = remember(count, stepPx) {
        mutableStateOf(heroWrap(startIndex.coerceIn(0, count - 1) * stepPx, trackPx))
    }
    val motion = remember(count) { mutableStateOf<Job?>(null) }

    val activeIndex by remember(count, stepPx) {
        derivedStateOf { heroSlotIndex(scroll.value / stepPx, count) }
    }
    val baseSlot by remember(count, stepPx) {
        derivedStateOf { floor(scroll.value / stepPx).toInt() }
    }

    val currentOnActiveChange by rememberUpdatedState(onActiveChange)
    LaunchedEffect(activeIndex, shows) {
        if (activeIndex in shows.indices) currentOnActiveChange(shows[activeIndex])
    }

    suspend fun settleToSlot(slot: Float) {
        val from = scroll.value
        val delta = heroWrapToNearest(slot * stepPx - from, trackPx)
        if (abs(delta) < 0.5f) {
            scroll.value = heroWrap(from + delta, trackPx)
            return
        }
        animate(0f, 1f, animationSpec = DsMotion.easeOut(DsMotion.NormalMs)) { t, _ ->
            scroll.value = heroWrap(from + delta * t, trackPx)
        }
    }

    // Turns requested by the CTA or a focused peer. `handled` keeps a request from
    // replaying when the pool changes under the carousel.
    var handled by remember(count) { mutableStateOf(controller.requests) }
    LaunchedEffect(controller.requests, count) {
        val steps = controller.requests - handled
        if (steps == 0) return@LaunchedEffect
        handled = controller.requests
        motion.value?.cancel()
        if (reducedMotion) {
            scroll.value = heroWrap(scroll.value + steps * stepPx, trackPx)
            return@LaunchedEffect
        }
        val target = round(scroll.value / stepPx) + steps
        motion.value = scope.launch { settleToSlot(target) }
    }

    // No pointer input at all: this is a d-pad surface, and a swipe that the
    // system turned into a tap opened playback from the hero.

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            // The two far cards exist only to keep the incoming poster warm and
            // already moving; they are never meant to be seen, so the ring is
            // cut at its own slot instead of bleeding under the billboard copy.
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        val halfWidth = constraints.maxWidth / 2f
        val span = minOf(count, GradientSliderSpec.Window)
        // Farthest first: the card nearest the centre paints over its neighbours.
        val offsets = remember(span) {
            (0 until span)
                .map { it - span / 2 }
                .sortedByDescending { abs(it) }
        }
        offsets.forEach { offset ->
            val index = ((baseSlot + offset) % count + count) % count
            key(index) {
                HeroSliderCard(
                    show = shows[index],
                    slot = baseSlot + offset,
                    scroll = scroll,
                    stepPx = stepPx,
                    trackPx = trackPx,
                    halfWidth = halfWidth,
                    cameraPx = cameraPx,
                )
            }
        }
    }
}

/**
 * One poster on the ring. Its translation, yaw and scale are read in the layer
 * block, so a turn invalidates drawing only — never layout or composition.
 *
 * It is a plain box, not a [SiteCard]: the ring takes no focus, so none of the
 * card's ring, focus scale or click handling would ever run.
 */
@Composable
private fun HeroSliderCard(
    show: Show,
    slot: Int,
    scroll: MutableState<Float>,
    stepPx: Float,
    trackPx: Float,
    halfWidth: Float,
    cameraPx: Float,
) {
    val shape = RoundedCornerShape(16.dp)
    val lightweight = LocalLightweightGraphics.current
    Box(
        modifier = Modifier
            .size(GradientSliderSpec.CardWidth, GradientSliderSpec.CardHeight)
            .graphicsLayer {
                val position = heroWrapToNearest(slot * stepPx - scroll.value, trackPx)
                val transform = heroCardTransform(position, halfWidth)
                translationX = position
                // The yaw and its camera are the ring's signature, and they are
                // also five perspective-mapped offscreen layers transforming at
                // once. Flattened on a budget stick the cards still slide and
                // scale into place; only the tilt goes.
                if (!lightweight) {
                    rotationY = transform.rotationY
                    transformOrigin = TransformOrigin(GradientSliderSpec.TransformOriginX, 0.5f)
                    cameraDistance = cameraPx
                }
                scaleX = transform.scale
                scaleY = transform.scale
            }
            .clip(shape)
            .background(Ds.colors.surfaceAlt, shape),
    ) {
        SiteArtwork(
            showTitle = show.title,
            imagePath = show.imagePath,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
        )
    }
}
