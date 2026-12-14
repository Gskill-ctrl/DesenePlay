package com.deseneplay.ui.tvx.site

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.DsMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/**
 * One focus ring that travels between focusables, instead of one ring fading out
 * here and another fading in there.
 *
 * On a remote the ring *is* the cursor. Today every card animates its own ring
 * colour, so when the D-pad moves, the old ring dissolves and a new one appears
 * somewhere else — the cursor does not move, it teleports, and that is most of
 * what makes a 10-foot UI feel detached from the buttons being pressed. Here a
 * single ring is drawn once above the content and its rect follows focus, so the
 * eye keeps tracking the object it was already looking at.
 *
 * Only offset, size and alpha animate, all inside the draw pass. Nothing here
 * invalidates layout, which is the same reason [SiteCard] keeps its lift in a
 * graphics layer — and it is cheaper than what it replaces, because a screenful
 * of cards no longer each runs a colour tween of their own.
 */
@Stable
class SiteFocusFlow internal constructor() {
    /**
     * Who holds the cursor. An opaque token per card, so a release from a card
     * that already lost focus cannot extinguish the ring a new card just took.
     */
    private var owner: Any? = null

    internal var target by mutableStateOf<FlowTarget?>(null)
        private set

    /** Flips when the cursor is held, so the host can fade rather than cut. */
    internal var held by mutableStateOf(false)
        private set

    /**
     * True when the cursor changed hands. A re-claim from the card already holding
     * it is not a hop — it is that card scrolling or growing under the ring, which
     * has to follow 1:1 rather than chase a tween.
     */
    internal var hop by mutableStateOf(true)
        private set

    /** Take the cursor. [token] is the calling card's own identity. */
    fun claim(token: Any, bounds: Rect, radiusPx: Float, color: Color) {
        // Read before the owner is reassigned: after that, nothing ever looks like
        // a handoff and the ring stops travelling entirely.
        val changedOwner = owner !== token
        owner = token
        // A pill is authored as RoundedCornerShape(999.dp). Drawing that literally
        // while travelling between a wide pill and a narrow one interpolates a
        // radius bigger than the box, which the canvas clamps to a circle: the ring
        // balloons into a blob mid-hop. A corner can never exceed half the short
        // edge, so clamp at the source and a pill stays a stadium all the way over.
        val cap = minOf(bounds.width, bounds.height) / 2f
        val radius = radiusPx.coerceIn(0f, cap)
        val previous = target
        // The card's own lift is a graphics-layer scale, and boundsInRoot carries
        // layer transforms — so while the 180 ms scale tween runs, this card's root
        // rect grows by sub-pixel amounts every frame. Without a dead band each of
        // those reports restarted the travel tween from scratch and the ring crawled
        // instead of arriving: measured settle went from ~150 ms to ~400 ms.
        if (previous != null && previous.color == color &&
            abs(previous.left - bounds.left) < 2f &&
            abs(previous.top - bounds.top) < 2f &&
            abs(previous.width - bounds.width) < 2f &&
            abs(previous.height - bounds.height) < 2f &&
            abs(previous.radiusPx - radius) < 2f
        ) {
            held = true
            return
        }
        hop = changedOwner
        target = FlowTarget(bounds.left, bounds.top, bounds.width, bounds.height, radius, color)
        held = true
    }

    /** Give the cursor up — but only if this card is the one holding it. */
    fun release(token: Any) {
        if (owner === token) {
            owner = null
            held = false
        }
    }
}

/** Where the ring is going. Scalars, not a [Rect], so each edge can animate. */
internal class FlowTarget(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val radiusPx: Float,
    val color: Color,
)

/** The installed flow, or null where none is hosted (phone, broadcast shell). */
val LocalSiteFocusFlow = staticCompositionLocalOf<SiteFocusFlow?> { null }

@Composable
fun rememberSiteFocusFlow(): SiteFocusFlow = remember { SiteFocusFlow() }

/**
 * Draw the travelling ring over a screen.
 *
 * Mount it as the last child of the root box that also holds the content, so the
 * stroke lands above artwork. Releasing fades it out instead of hiding it, which
 * is what stops a handoff (release then claim, in the same frame) from flickering.
 *
 * A move only travels when it is short and the ring is already lit: an item that
 * appears from nothing is shown where it is, and a jump further than [farJump]
 * snaps. Sliding the cursor a third of the way across a 1080p screen is exactly
 * the lag a remote user feels, and holding a direction key repeats faster than
 * any honest travel time.
 */
@Composable
fun SiteFocusFlowHost(
    flow: SiteFocusFlow,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = SiteMetrics.FocusRing,
    farJump: Dp = 340.dp,
) {
    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }
    val farPx = with(density) { farJump.toPx() }

    // Held as Animatables and read in the draw pass, so a move repaints the ring
    // instead of recomposing the screen that contains it.
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val w = remember { Animatable(1f) }
    val h = remember { Animatable(1f) }
    val r = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    val target = flow.target

    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        val moved = hypot(t.left - x.value, t.top - y.value)
        val travels = !reducedMotion && flow.hop && alpha.value > 0.5f && moved in 1f..farPx
        if (!travels) {
            x.snapTo(t.left)
            y.snapTo(t.top)
            w.snapTo(t.width)
            h.snapTo(t.height)
            r.snapTo(t.radiusPx)
        } else {
            val spec: AnimationSpec<Float> = DsMotion.easeOut(150)
            launch { x.animateTo(t.left, spec) }
            launch { y.animateTo(t.top, spec) }
            launch { w.animateTo(t.width, spec) }
            launch { h.animateTo(t.height, spec) }
            launch { r.animateTo(t.radiusPx, spec) }
        }
    }

    LaunchedEffect(flow.held) {
        alpha.animateTo(if (flow.held) 1f else 0f, tween(if (flow.held) 90 else 160))
    }

    Spacer(modifier = modifier.fillMaxSize().drawWithContent {
        drawContent()
        val t = target ?: return@drawWithContent
        val a = alpha.value
        if (a > 0.01f && t.width > 1f && t.height > 1f) {
            drawRoundRect(
                color = t.color,
                topLeft = Offset(x.value, y.value),
                size = Size(w.value, h.value),
                cornerRadius = CornerRadius(r.value),
                alpha = a,
                style = Stroke(width = strokePx),
            )
        }
    })
}

/**
 * Corner radius of [shape] in pixels, for reporting to the host. Only
 * [RoundedCornerShape] carries one; anything else gets a square ring.
 */
internal fun shapeRadiusPx(shape: Shape, sizePx: Size, density: Density): Float {
    val corner = (shape as? RoundedCornerShape)?.topStart ?: return 0f
    return corner.toPx(sizePx, density)
}
