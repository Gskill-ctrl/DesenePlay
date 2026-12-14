package com.deseneplay.ui.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Motion tokens.
 *
 * The site's transitions and the report's easing curves: `--ease-out`
 * `cubic-bezier(.22,1,.36,1)` for entrances and lifts.
 */
object DsMotion {
    /** `transform .18s` / `background .18s` — hover and press. */
    const val FastMs: Int = 180

    /** `border-color .2s` / `opacity .2s`. */
    const val QuickMs: Int = 200

    /** `transform .4s var(--ease-out)` — card art hover. */
    const val NormalMs: Int = 300

    /** `--duration-slow` — editorial entrance. */
    const val SlowMs: Int = 600

    /**
     * `0.45s power2.out` — the hero ground's crossfade from one poster's
     * dominant colours to the next (gradientslider's `duration: 0.45`).
     */
    const val GradientMs: Int = 450

    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** Entrance/lift spec built on [EaseOut]. */
    fun <T> easeOut(durationMillis: Int = NormalMs): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = EaseOut)

    /** Card art hover: `scale(1.045-1.06)`. */
    const val HoverScale: Float = 1.045f
}

/**
 * The reduced-motion preference, threaded from the Settings toggle into every
 * composable that animates. Reads `false` by default so screens that haven't
 * wired the provider still behave like the motion-enabled baseline.
 */
val LocalReducedMotion = staticCompositionLocalOf<Boolean> { false }

/**
 * Provide the reduced-motion preference to a subtree.
 *
 * Call this at the root of the shell (DesenePlayTheme / DesenePlayTvTheme)
 * once the preference is collected from the ViewModel; every `animate*` and
 * `basicMarquee` call below it then branches on it.
 */
@Composable
fun ReducedMotionProvider(reducedMotion: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion, content = content)
}

/**
 * The "lightweight graphics" preference: the TV-stick setting that drops the
 * per-card shadow layer and the rotating kids ring.
 *
 * Read by [com.deseneplay.ui.components.FilmCard] and the catalog skeleton so a
 * stored preference reaches every poster without threading a parameter through
 * five call sites. Defaults to `false`, so a subtree that never provides it
 * behaves like the full-graphics baseline.
 */
val LocalLightweightGraphics = staticCompositionLocalOf<Boolean> { false }

/**
 * Provide the lightweight-graphics preference to a subtree.
 *
 * Call this beside [ReducedMotionProvider] at the shell root, where the setting
 * is already collected from the ViewModel.
 */
@Composable
fun LightweightGraphicsProvider(lightweightGraphics: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLightweightGraphics provides lightweightGraphics, content = content)
}