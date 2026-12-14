package com.deseneplay.ui.tvx.site

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil.compose.AsyncImage
import com.deseneplay.ui.debug.recomp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.LocalTvxSound

/**
 * The site frames' 1920 x 1080 composition kit.
 *
 * The exported frames (`ui-rework/`) are authored in a 1920 x 1080 dp canvas and
 * scaled by `SiteStage`, so every measurement here is in design dp. Type sizes
 * are the frame values, built on the TV ramp's font families: Bebas for display,
 * Nunito for reading, JetBrains Mono for kickers.
 *
 * Interaction is d-pad first: [SiteCard] is the one focusable surface (2 dp
 * visual ring, 1.02–1.03 lift, FX sounds), so every button, poster, slot and
 * nav item shares the same focus language.
 */

object SiteMetrics {
    val HeaderHeight: Dp = 128.dp
    val TickerHeight: Dp = 72.dp
    val CardRadius: Dp = 18.dp
    val HeroRadius: Dp = 26.dp

    /** 10-foot focus target: 56 px on the 1080p canvas (LG's floor is 54). */
    val MinTarget: Dp = 56.dp

    /** Primary/secondary CTA height. 72 px reads as a button from the couch. */
    val CtaHeight: Dp = 72.dp

    /** 4 design px → 2 physical px at 1080p, above the 2 px TV flicker floor. */
    val FocusRing: Dp = 4.dp
}

/**
 * Character budgets for the two strings a 10-foot layout has to shorten.
 *
 * They are the widest values that fit their own surface, measured against the
 * lifted 10-foot type: a ticker slot on one 1080p line, and a poster card's
 * meta line at 176 dp.
 */
internal const val TickerLabelChars: Int = 34
internal const val CardMetaChars: Int = 20

// ─────────────────────────────────────────────────────────────────────────────
// The 10-foot type lift
// ─────────────────────────────────────────────────────────────────────────────
// The frames were authored at web sizes: 10–20 px body copy and a 14 px CTA
// label. At the 3 m viewing distance a 1920-wide canvas needs ~24 px reading
// copy, so the site helpers lift every authored size through the scale below.
// Keeping the lift here (rather than editing 150 call sites) preserves the
// frames' hierarchy while making one rule govern TV legibility.

internal fun siteFocusAnimationDurationMs(reducedMotion: Boolean, durationMs: Int): Int =
    if (reducedMotion) 0 else durationMs

/** Body floor: 24 px for reading copy, 18–22 px for small labels. */
internal fun tenFootBodySize(size: Int): Int = when {
    size <= 10 -> 18
    size <= 12 -> 20
    size <= 13 -> 22
    size <= 20 -> 24
    size <= 24 -> 28
    size <= 28 -> 32
    else -> size
}

/** Line height follows the lifted size and keeps the authored airiness. */
internal fun tenFootLineHeight(size: Int, lineHeight: Int): Int {
    val lifted = tenFootBodySize(size)
    return maxOf(lifted + 6, (lineHeight * 1.28f).toInt())
}

/** Kickers and metadata: never below 18 px at 1080p. */
internal fun tenFootMonoSize(size: Int): Int = when {
    size <= 9 -> 16
    size <= 11 -> 18
    size <= 13 -> 20
    size <= 15 -> 22
    else -> size
}

/** Section titles keep their dominance: no display text below 36 px. */
internal fun tenFootDisplaySize(size: Int): Int = when {
    size <= 28 -> 36
    size <= 34 -> 40
    size <= 44 -> 44
    else -> size
}

@Composable
fun siteDisplay(size: Int, tracking: Float = 0f): TextStyle {
    val base = Ds.type.displayXl
    // Memoised on the ramp's own style, so the lift is computed once per
    // (theme, size, tracking) instead of once per recomposition. A screen that
    // cannot skip used to rebuild dozens of these objects per tick of the guide
    // clock, and on a 2 GB stick that allocation is what turns a tick into a
    // dropped frame. A theme or seasonal change moves `base` and rebuilds them.
    return remember(base, size, tracking) {
        val lifted = tenFootDisplaySize(size)
        base.copy(
            fontSize = lifted.sp,
            lineHeight = (lifted + 2).sp,
            letterSpacing = tracking.sp,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
fun siteBody(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal): TextStyle {
    val base = Ds.type.body
    return remember(base, size, lineHeight, weight) {
        base.copy(
            fontSize = tenFootBodySize(size).sp,
            lineHeight = tenFootLineHeight(size, lineHeight).sp,
            fontWeight = weight,
        )
    }
}

@Composable
fun siteMono(size: Int, tracking: Float = 1.8f, weight: FontWeight = FontWeight.Medium): TextStyle {
    val base = Ds.type.eyebrow
    return remember(base, size, tracking, weight) {
        val lifted = tenFootMonoSize(size)
        base.copy(
            fontSize = lifted.sp,
            lineHeight = (lifted + 6).sp,
            letterSpacing = tracking.sp,
            fontWeight = weight,
        )
    }
}

/** CTA label: the one deliberate size above body copy, so actions lead. */
@Composable
fun siteCtaLabel(): TextStyle {
    val base = Ds.type.button
    return remember(base) {
        base.copy(
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * One focusable site surface.
 *
 * @param focusRequester the entry-focus target for a screen; other cards leave
 *   it null and take part in normal d-pad traversal.
 */
@Composable
fun SiteCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SiteMetrics.CardRadius),
    background: Color = Ds.colors.surface,
    borderColor: Color = Ds.colors.glassLine,
    focusColor: Color = Ds.colors.focus,
    focusedScale: Float = 1.02f,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val sound = LocalTvxSound.current
    // When a travelling-ring host is installed on this screen the ring is drawn by
    // it and not here, so this card only reports where it is. Null on the phone and
    // broadcast shells, which keep today's per-card ring.
    val flow = LocalSiteFocusFlow.current
    // Opaque identity: a release from a card that already lost focus must not
    // extinguish the ring a new card took during the same handoff.
    val flowToken = remember { Any() }
    var flowBounds by remember { mutableStateOf(Rect.Zero) }
    val localDensity = LocalDensity.current
    fun reportToFlow() {
        if (flow != null && flowBounds != Rect.Zero) {
            flow.claim(
                flowToken,
                flowBounds,
                shapeRadiusPx(shape, flowBounds.size, localDensity),
                focusColor,
            )
        }
    }
    val reducedMotion = com.deseneplay.ui.design.LocalReducedMotion.current
    val lightweight = com.deseneplay.ui.design.LocalLightweightGraphics.current
    val layoutDirection = LocalLayoutDirection.current
    val focusScaleDuration = siteFocusAnimationDurationMs(reducedMotion, 180)
    val focusRingDuration = siteFocusAnimationDurationMs(reducedMotion, 150)
    // Held as State and read inside the layer/draw lambdas below: reading the
    // animation here made every card recompose — and re-measure, because the
    // border width changed — on every frame of the 180 ms focus tween.
    val scale = animateFloatAsState(
        targetValue = if (focused) focusedScale else 1f,
        animationSpec = tween(focusScaleDuration, easing = DsMotion.EaseOut),
        label = "site-card-scale",
    )
    val ring = animateColorAsState(
        // With a host the ring colour never leaves the resting border: the
        // travelling stroke replaces this tween instead of doubling up on it.
        targetValue = if (focused && flow == null) focusColor else borderColor,
        animationSpec = tween(focusRingDuration),
        label = "site-card-ring",
    )
    // The entry target must claim focus once *it* is composed, not once the
    // screen composition starts: Home's CTA only exists after the catalog
    // arrives, and a one-shot request from the screen landed on nothing.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    if (focusRequester != null) {
        LaunchedEffect(focusRequester, windowFocused) {
            // Requesting while the launcher still owns window focus is ignored;
            // Compose then gives the first focusable item the focus.
            if (!windowFocused) return@LaunchedEffect
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }
    if (flow != null) {
        // Navigation tears the focused card down without an unfocus event, which
        // would otherwise leave the ring painted on the screen that replaced it.
        DisposableEffect(flowToken) {
            onDispose { flow.release(flowToken) }
        }
        // The launcher taking window focus does not unfocus the node: the ring has
        // to go, and come back when this window owns focus again.
        LaunchedEffect(windowFocused, focused) {
            if (!windowFocused) flow.release(flowToken) else if (focused) reportToFlow()
        }
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = SiteMetrics.MinTarget, minHeight = SiteMetrics.MinTarget)
            // The lift lives in the graphics layer, so a focus animation only
            // invalidates drawing, never layout. The layer is deliberately left
            // unclipped: the focus ring is stroked *outside* the card, so this
            // node has to be allowed to paint past its own bounds. The content
            // keeps its rounded clip from the draw block below.
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            // Budget hardware gets its rounded corners from one clip in the
            // layer below, not from a clip path in every draw pass.
            .then(if (lightweight) Modifier.clip(shape) else Modifier)
            .background(background, shape)
            // One ring, painted above the content so full-bleed artwork cannot
            // hide it, and drawn instead of a border modifier so its width never
            // invalidates layout. `drawWithCache` builds each outline once per
            // size, so a focus tween only repaints.
            .drawWithCache {
                // Budget path (ticket 12). The profile puts ~49% of scroll CPU
                // in the render pipeline with rounded-rectangle geometry as its
                // signature: an anti-aliased convex tessellation and a clip
                // stack per card, from a rounded clip plus a stroked ring on
                // every one. Here a card builds one outline, clips once in the
                // layer above, strokes nothing while resting and strokes once
                // while focused — no path boolean, no second clip stack.
                if (lightweight) {
                    val density: Density = this
                    val strokeWidth = SiteMetrics.FocusRing.toPx()
                    val ringPath = Path().apply {
                        addOutline(shape.createOutline(size, layoutDirection, density))
                    }
                    return@drawWithCache onDrawWithContent {
                        drawContent()
                        if (focused && flow == null) {
                            drawPath(ringPath, ring.value, style = Stroke(strokeWidth))
                        }
                    }
                }
                val density: Density = this
                // A stroke straddles its path, so the path for a stroke of
                // `width` is the card shrunk by `width`: the whole line then
                // sits inside the card.
                fun ringPath(width: Float): Path {
                    val w = width.coerceAtMost(minOf(size.width, size.height))
                    val outline = shape.createOutline(
                        Size(size.width - w, size.height - w),
                        layoutDirection,
                        density,
                    )
                    return Path().apply {
                        addOutline(outline)
                        translate(Offset(w / 2f, w / 2f))
                    }
                }
                val focusRingWidth = SiteMetrics.FocusRing.toPx()
                val cardOutline = Path().apply {
                    addOutline(shape.createOutline(size, layoutDirection, density))
                }
                // The focused ring hugs the card from the outside: the card
                // path is stroked at twice the ring width and the inner half is
                // clipped away, so the line never covers artwork or labels. A
                // ring is a control affordance around the card, not an overlay
                // on its content.
                val outsideCard = Path().apply {
                    addRect(
                        Rect(
                            left = -focusRingWidth,
                            top = -focusRingWidth,
                            right = size.width + focusRingWidth,
                            bottom = size.height + focusRingWidth,
                        ),
                    )
                    op(this, cardOutline, PathOperation.Difference)
                }
                val restingRing = ringPath(1.dp.toPx())
                onDrawWithContent {
                    // The rounded clip the graphics layer used to apply, now
                    // that the layer has to stay unclipped for the ring.
                    clipPath(cardOutline) { this@onDrawWithContent.drawContent() }
                    if (focused && flow == null) {
                        clipPath(outsideCard) {
                            drawPath(
                                path = cardOutline,
                                color = ring.value,
                                style = Stroke(focusRingWidth * 2f),
                            )
                        }
                    } else {
                        drawPath(path = restingRing, color = ring.value, style = Stroke(1.dp.toPx()))
                    }
                }
            }
            .onFocusChanged {
                // The clickable below is the focus target, so this node reports
                // hasFocus=true while isFocused stays false. Watching isFocused
                // made every ring invisible on the TV.
                val nowFocused = it.hasFocus
                if (nowFocused && !focused) sound?.focus()
                if (nowFocused) reportToFlow() else flow?.release(flowToken)
                focused = nowFocused
            }
            .onGloballyPositioned { coords ->
                // Track the card even while unfocused: this is what tells the ring
                // where the card is by the time focus arrives, and a scroll that
                // moves the focused card has to move the ring with it.
                val bounds = coords.boundsInRoot()
                if (bounds != flowBounds) {
                    flowBounds = bounds
                    if (focused) reportToFlow()
                }
            }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                sound?.select()
                onClick()
            },
        content = { content(focused) },
    )
}

/** Poster that fills its own box. */
@Composable
fun SiteArtwork(
    showTitle: String,
    imagePath: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    rotation: Float = 0f,
) {
    // A graphics layer is an offscreen buffer on a stick's GPU, and most callers
    // pass no rotation at all — the tilt belongs to the kids ring. Ask for the
    // layer only when something actually rotates.
    val tilt = if (rotation == 0f) Modifier else Modifier.graphicsLayer { rotationZ = rotation }
    Box(
        modifier = modifier
            .then(tilt)
            .clip(shape)
            .background(Ds.colors.surfaceAlt)
            .border(1.dp, Ds.colors.glassLine, shape),
    ) {
        if (imagePath.isNotBlank()) {
            AsyncImage(
                model = imagePath,
                contentDescription = showTitle,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Outlined metadata pill (`1995`, `85 episoade`, `BOOMERANG`). */
@Composable
fun SiteMetaPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Ds.colors.text,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Ds.colors.glass)
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = siteMono(14, tracking = 0.4f),
            color = tint,
            maxLines = 1,
        )
    }
}

enum class SiteButtonVariant { Primary, Secondary }

@Composable
fun SiteButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    variant: SiteButtonVariant = SiteButtonVariant.Primary,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    val primary = variant == SiteButtonVariant.Primary
    // Ds.colors.cta is the frames' pale periwinkle (#D7C9FF) — one source for
    // the colour, not a literal repeated per property.
    val cta = Ds.colors.cta
    SiteCard(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minHeight = SiteMetrics.CtaHeight),
        shape = RoundedCornerShape(999.dp),
        // One primary accent app-wide: the pale periwinkle (#D7C9FF) the frames
        // give the main action. Home's "Descoperă", the detail's "Vizionează
        // acum" and the player's "Redă" are all this pill now, so "the thing
        // to press" is one colour a viewer learns once.
        background = if (primary) cta.copy(alpha = if (enabled) 1f else 0.35f) else Ds.colors.glass,
        borderColor = if (primary) cta.copy(alpha = if (enabled) 1f else 0.35f) else Ds.colors.glassLine,
        focusColor = Ds.colors.focus,
        focusedScale = 1.04f,
        focusRequester = focusRequester,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 30.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = if (primary && enabled) Ds.colors.ink else Ds.colors.muted,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = label,
                style = siteCtaLabel(),
                color = when {
                    !enabled -> Ds.colors.muted
                    primary -> Ds.colors.ink
                    else -> Ds.colors.text
                },
                maxLines = 1,
            )
        }
    }
}

/** One header nav item: a pill that only lights up when selected or focused. */
@Composable
private fun SiteNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    SiteCard(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        background = if (selected) Ds.colors.glassStrong else Color.Transparent,
        borderColor = if (selected) Ds.colors.glassLine else Color.Transparent,
        focusColor = Ds.colors.focus,
        focusedScale = 1.03f,
    ) {
        Text(
            text = label,
            style = siteBody(20, 24),
            color = if (selected) Ds.colors.text else Ds.colors.muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            maxLines = 1,
        )
    }
}

/**
 * The site header, live: decorative brand, five sections, search → the TV
 * search screen, the clock and "Lista mea" → My List, avatar → Settings.
 */
@Composable
fun SiteHeader(navController: NavHostController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    Column(modifier = modifier.fillMaxWidth().background(Ds.colors.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SiteMetrics.HeaderHeight)
                .padding(start = 50.dp, end = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The frame's rendered mark, extracted verbatim from
            // `01 · Home - No History.png` (gradient d-blob, ink bowl, gold
            // spark and glow). 43x40 design px at the reference's x=50, so the
            // wordmark still starts at x=104. The mark is decorative: it is not
            // a focus stop, so the first D-pad landing is the nav itself.
            Image(
                painter = painterResource(com.deseneplay.R.drawable.site_logo),
                contentDescription = null,
                modifier = Modifier.size(width = 48.dp, height = 45.dp),
                contentScale = ContentScale.Fit,
            )

            Spacer(Modifier.width(11.dp))

            Text(
                text = "deseneplay",
                style = siteBody(36, 40, FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
                color = Ds.colors.text,
                maxLines = 1,
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Ds.colors.cyan),
            )

            Spacer(Modifier.width(20.dp))

            val navItems = listOf(
                Triple("Descoperă", Screen.Home.route, Screen.isTabRoute(route, Screen.Home)),
                Triple("Desene", Screen.Catalog.route, Screen.isTabRoute(route, Screen.Catalog)),
                Triple("Colecții", Screen.Collections.route, route == Screen.Collections.route),
                Triple("Canale Live", Screen.Channels.route, route == Screen.Channels.route),
                Triple("Grila", Screen.Program.route, route == Screen.Program.route),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                navItems.forEach { (label, target, selected) ->
                    SiteNavItem(
                        label = label,
                        selected = selected,
                        onClick = { navController.navigateSiteRoute(target) },
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // The reference's search field is a control, not an input: on a
            // remote, opening the search screen is the only way to type.
            SiteCard(
                onClick = { navController.navigate(Screen.Search.route) },
                modifier = Modifier.width(380.dp),
                shape = RoundedCornerShape(30.dp),
                background = Ds.colors.glass,
                borderColor = Ds.colors.glassLine,
                focusColor = Ds.colors.focus,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        tint = Ds.colors.muted,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Caută un desen…",
                        style = siteBody(18, 22),
                        color = Ds.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(24.dp))

            SiteCard(
                onClick = { navController.navigate(Screen.MyList.route) },
                shape = RoundedCornerShape(999.dp),
                background = Color.Transparent,
                borderColor = Ds.colors.glassLine,
                focusColor = Ds.colors.focus,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Heart,
                        contentDescription = null,
                        tint = Ds.colors.muted,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Lista mea",
                        style = siteBody(17, 20),
                        color = Ds.colors.muted,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            SiteCard(
                onClick = { navController.navigate(Screen.Settings.route) },
                shape = RoundedCornerShape(18.dp),
                background = Ds.colors.cyan,
                borderColor = Ds.colors.cyan,
                // The ring sits outside the tile, so it has to read on the dark
                // page: the near-white ring, not ink on cyan.
                focusColor = Ds.colors.focus,
            ) {
                Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "T",
                        style = siteBody(24, 28),
                        color = Ds.colors.ink,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Ds.colors.line),
        )
    }
}

/** A nav jump that never stacks a second copy of a tab. */
fun NavHostController.navigateSiteRoute(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(Screen.Home.route) { inclusive = false }
        launchSingleTop = true
    }
}

/** The channel tint used by a card or slot. */
@Composable
fun channelAccent(channel: com.deseneplay.domain.models.Channel): Color =
    DsChannelTint.of(channel).accent

@Immutable
data class SiteTickerItem(val label: String, val slug: String)

/**
 * What the "ACUM ÎN EMISIE" strip renders.
 *
 * The holder exists for one reason the compiler cannot work around: a composable
 * that *reads* a `List` parameter is never skippable, because `List` is mutable,
 * so an unchanged reference does not prove unchanged content. Wrapping the list
 * in an `@Immutable` type is the promise the compiler needs, and it is the same
 * device [com.deseneplay.domain.models.Show] already uses for its episode list.
 *
 * Built from a `remember`ed list at every call site, which is what keeps the
 * promise: nothing mutates the wrapped list in place.
 */
@Immutable
data class SiteTickerStrip(val items: List<SiteTickerItem>)

/**
 * The bottom "ACUM ÎN EMISIE" strip shared by Home and Canale. It is a fixed
 * sibling of the scrolling content, so it never scrolls out of the frame.
 * Entries always navigate to a real show; the caller supplies live slots when
 * the schedule is available and a catalog fallback when it is not.
 */
@Composable
fun SiteTicker(
    strip: SiteTickerStrip,
    onShow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    recomp("SiteTicker")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(SiteMetrics.TickerHeight)
            .padding(horizontal = 48.dp)
            .clip(RoundedCornerShape(36.dp))
            .background(Ds.colors.glass)
            .border(1.dp, Ds.colors.line, RoundedCornerShape(36.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 230.dp, height = 44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Ds.colors.pink),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = "◔", style = siteBody(14, 18), color = Ds.colors.ink)
                Text(
                    text = "ACUM ÎN EMISIE",
                    style = siteMono(14, tracking = 0.9f),
                    color = Ds.colors.ink,
                )
            }
        }
        strip.items.forEach { item ->
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = 26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Ds.colors.pink),
            )
            SiteCard(
                onClick = { onShow(item.slug) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                background = Color.Transparent,
                borderColor = Color.Transparent,
                focusColor = Ds.colors.focus,
            ) {
                Text(
                    text = item.label,
                    style = siteBody(14, 20),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ds.colors.pink),
        )
    }
}
