package com.deseneplay.ui.tvx

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.tvx.site.LocalSiteFocusFlow
import com.deseneplay.ui.tvx.site.SiteBackPolicy
import com.deseneplay.ui.tvx.site.SiteFocusFlowHost
import com.deseneplay.ui.tvx.site.navigateSiteRoute
import com.deseneplay.ui.tvx.site.rememberSiteFocusFlow

/**
 * The TV shell: the site's own 10-foot composition.
 *
 * Every route mounts a live screen authored at the frames' 1920 x 1080 canvas.
 * [SiteStage] scales that canvas to the TV's measured size, so the exported
 * screens' geometry and type sizes are preserved while all content, focus and
 * navigation come from the real ViewModels. The exported Figma drawings in
 * `ui/generated/` are no longer mounted on the TV.
 */
@Composable
internal fun TvxShell(
    navController: NavHostController,
    startDestination: String,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val backFallback = SiteBackPolicy.fallbackFor(route)

    Box(modifier = Modifier.fillMaxSize().background(Ds.colors.background)) {
        // One ring for the whole screen, travelling between cards. It is hosted
        // here rather than inside SiteStage because the stage scales its canvas in
        // a graphics layer, and the ring tracks root coordinates.
        val flow = rememberSiteFocusFlow()
        val reducedMotion = LocalReducedMotion.current
        CompositionLocalProvider(LocalSiteFocusFlow provides flow) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize(),
                // Instant route changes on the TV: no cross-fade to sit through, and
                // no concurrent old/new composables while the stage re-subcomposes.
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                tvxRoutes(navController)
            }
        }

        SiteFocusFlowHost(flow = flow, reducedMotion = reducedMotion)

        // The five site screens with a Figma frame already wire their own
        // actions. This catches every other non-root route (search, profile,
        // community, detail, tabs) so a deep link can never leave Back exiting
        // the launcher from a content page. The channel and player opt out in
        // the policy because they own more specific fallbacks.
        BackHandler(enabled = backFallback != null) {
            if (!navController.popBackStack()) {
                navController.navigateSiteRoute(backFallback.orEmpty())
            }
        }
    }
}

/**
 * The design's own canvas, in dp: FigCraft exports the frame's 1920 x 1080 px
 * as dp, so one design pixel is one dp here and [SiteStage] scales the whole
 * composition down to the window the app is actually handed.
 *
 * On the reference stick (sabrina, Dec 2025) that window is 1920 x 1080 even
 * though the HDMI link carries a 4K mode (`mode 503, 3840x2160`), and
 * SurfaceFlinger shows why the app cannot claim more: its layer presents
 * `sourceCrop=[0 0 1920 1080] -> displayFrame=[0 0 3840 2160]`. The cap is
 * framework-imposed, not a leftover from testing - `wm size` reports the
 * override with no per-package entry and both `display_size_overrides` and
 * `display_density_overrides` are null - and the display pipeline does the
 * upscale, so the panel gets the same pixels however Compose is asked.
 *
 * Replacing the layer scale with a fitted `LocalDensity` (so one design dp is
 * one real pixel) was implemented, measured and reverted: navigation CPU p50
 * went 101ms -> 109ms, title-band glyph steepness 49.9 -> 47.9, and Coil's
 * decoded posters halved from 76x108 to 38x54. Layout came back with identical
 * node counts, so the pop that looked available here was not available.
 */
internal const val SiteDesignWidthDp: Float = 1920f
internal const val SiteDesignHeightDp: Float = 1080f

/**
 * Scale that fits the 1920 x 1080 dp design canvas into the measured stage,
 * preserving aspect ratio and never exceeding 1:1 (an enlarged pixel dump reads
 * as blur, a cropped one as a broken screen).
 */
internal fun siteStageScale(availableWidthDp: Float, availableHeightDp: Float): Float {
    if (availableWidthDp <= 0f || availableHeightDp <= 0f) return 0f
    val scale = minOf(availableWidthDp / SiteDesignWidthDp, availableHeightDp / SiteDesignHeightDp)
    return if (scale > 1f) 1f else scale
}

/**
 * Draws one live screen at its authored size, scaled to the stage and clipped
 * to it. Focus coordinates are transformed with the layer, so the d-pad ring
 * lands on the scaled pixels.
 */
@Composable
internal fun SiteStage(content: @Composable () -> Unit) {
    // The TV window is 960 x 540 dp on both reference panels. Reading it from
    // the configuration avoids BoxWithConstraints' subcomposition, which the
    // device crashed inside while a route changed (SlotTable key index -5).
    val configuration = LocalConfiguration.current
    val scale = siteStageScale(
        configuration.screenWidthDp.toFloat(),
        configuration.screenHeightDp.toFloat(),
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Ds.colors.background),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                // requiredSize, not size: the parent's 960 x 540 dp constraints
                // would otherwise coerce the authored canvas and crop it before
                // the scale is applied.
                .requiredSize(SiteDesignWidthDp.dp, SiteDesignHeightDp.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin.Center
                },
        ) {
            content()
        }
    }
}
