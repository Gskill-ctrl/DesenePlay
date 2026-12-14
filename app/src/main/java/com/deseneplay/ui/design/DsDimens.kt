package com.deseneplay.ui.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Radii, spacing, layout metrics and elevation, transcribed from the design
 * system report (`spacing` / `shadows` / `components` sections).
 */

/** Border radii. `card` and `tile` are the component-spec values. */
object DsRadius {
    val Card: Dp = 10.dp
    val Sm: Dp = 12.dp
    val Tile: Dp = 16.dp
    val Md: Dp = 18.dp
    val Lg: Dp = 26.dp
    val Pill: Dp = 999.dp
}

/**
 * The 4pt gap scale. The sides of the scale keep the report's names
 * (`--gap-xxxsmall` … `--gap-xxxlarge`); component-local values such as the
 * 9/12/18/22px steps stay inside the component that needs them.
 */
object DsSpace {
    val Xxxs: Dp = 4.dp
    val Xxs: Dp = 6.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 10.dp
    val Md: Dp = 14.dp
    val Lg: Dp = 16.dp
    val Xl: Dp = 20.dp
    val Xxl: Dp = 24.dp
    val Xxxl: Dp = 32.dp
}

/**
 * Structural metrics shared by both form factors.
 *
 * Phone and TV agree on the card aspect ratios, the content grid and the
 * elevation ramp; the TV-only entry metrics are the safe area and rail from the
 * wireframe reference (`docs/wireframe-reference.md`).
 */
object DsLayout {
    /** `.card-art` aspect on desktop/TV. */
    const val CardAspect: Float = 1.66f

    /** `.card-art` aspect on mobile. */
    const val CardAspectMobile: Float = 1.36f

    /** Breakpoint where [CardAspectMobile] applies. */
    const val MobileWidthDp: Int = 600

    /** `.site-header` height; the app's own header is the compact variant. */
    val HeaderHeight: Dp = 64.dp

    // ── TV-specific tokens (from wireframe spec) ───────────────────────────────────
    /** TV rail width: 120dp as specified in wireframe reference. */
    val RailWidth: Dp = 120.dp

    /** TV overscan/safe area inset: 54dp (5% of 1080px height). */
    val SafeAreaInsetTop: Dp = 54.dp
    val SafeAreaInsetSide: Dp = 96.dp  // (1920 - 1680) / 2

    /** Content zone width: 1680dp between left=168 and right=1824. */
    const val ContentZoneWidth: Int = 1656

    /** Content zone left edge from rail + margin. */
    val ContentZoneLeft: Dp = 168.dp
}

/**
 * The two elevations the app draws. The report's full ladder (2/5/10/25px) is
 * in `deseneplay_design_system/report`; add rungs when a component needs one.
 */
object DsElevation {
    val Level0: Dp = 0.dp

    /** Card hover/focus lift — `.film-card:hover` keeps a 4px shadow. */
    val Hover: Dp = 4.dp
}

/** Stroke widths: the 3px progress track and the hairlines. */
object DsStroke {
    val Progress: Dp = 3.dp
    val Hairline: Dp = 1.dp
}
