package com.deseneplay.ui.design

import android.content.res.AssetManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.deseneplay.domain.models.Channel

/**
 * The DesenePlay theme.
 *
 * One theme, two ramps. Everything the UI draws comes from here:
 *
 * ```
 * DsTheme(ramp = DsRamp.App, season = DsSeason.Halloween, channel = Channel.Jetix) {
 *     Text("…", color = Ds.colors.text, style = Ds.type.h2)
 * }
 * ```
 *
 * Resolution order is palette → season → channel ([DsPalette.toScheme],
 * [DsColorScheme.withChannel]); there is exactly one table per palette, one per
 * season and one per channel, so a design-system change is a one-line change.
 *
 * Prefer the named entry points ([DesenePlayTheme] for phones, [DesenePlayTvTheme]
 * for the 10-foot UI); [DsTheme] is the shared implementation.
 *
 * @param ramp which type ramp to resolve.
 * @param palette which colour palette to resolve.
 * @param season seasonal overlay; [DsSeason.Default] for none.
 * @param channel channel overlay; `null` for none. Wins over [season].
 */
@Composable
fun DsTheme(
    ramp: DsRamp,
    palette: DsPalette,
    content: @Composable () -> Unit,
    season: DsSeason = DsSeason.Default,
    channel: Channel? = null,
) {
    val assets = LocalContext.current.assets
    val type = remember(ramp, assets) { dsTypeOf(ramp, assets) }
    val colors = remember(palette, season, channel) {
        palette.toScheme(season).withChannel(channel)
    }

    MaterialTheme(
        colorScheme = colors.toMaterialScheme(),
        typography = type.material,
        shapes = DsShapes,
    ) {
        CompositionLocalProvider(
            LocalDsColors provides colors,
            LocalDsType provides type,
            content = content,
        )
    }
}

/**
 * Phone/tablet entry point.
 *
 * Both form factors now read the same skin: the broadcast palette the 10-foot
 * shell renders (near-black ground, amber action accent, signal cyan/pink),
 * on the smaller `mobile` type ramp over the same Bebas/Nunito/Mono families.
 * The seasonal overlay still applies on top.
 */
@Composable
fun DesenePlayTheme(
    seasonalTheme: DsSeason = DsSeason.Default,
    channel: Channel? = null,
    content: @Composable () -> Unit,
) {
    DsTheme(
        ramp = DsRamp.App,
        palette = DsPalette.Broadcast,
        season = seasonalTheme,
        channel = channel,
        content = content,
    )
}

/** Android TV entry point: the 10-foot ramp over the desktop palette. */
@Composable
fun DesenePlayTvTheme(content: @Composable () -> Unit) {
    DsTheme(
        ramp = DsRamp.TenFoot,
        palette = DsPalette.Web,
        content = content,
    )
}

/**
 * UI-polish (B) entry point: the broadcast ramp over the handoff's amber skin.
 * A/B testing keeps [DesenePlayTvTheme] untouched for the rail variant.
 */
@Composable
fun DesenePlayTvBroadcastTheme(content: @Composable () -> Unit) {
    DsTheme(
        ramp = DsRamp.Broadcast,
        palette = DsPalette.Broadcast,
        content = content,
    )
}

/**
 * Design-system accessors for composables:
 * `Ds.colors.accent`, `Ds.type.h2`, `Ds.ramp`.
 */
object Ds {
    val colors: DsColorScheme
        @Composable @ReadOnlyComposable get() = LocalDsColors.current

    val type: DsType
        @Composable @ReadOnlyComposable get() = LocalDsType.current
}

internal val LocalDsColors = staticCompositionLocalOf { DsPalette.App.toScheme(DsSeason.Default) }
internal val LocalDsType = staticCompositionLocalOf<DsType> {
    error("DsType is only available inside DsTheme")
}

/** `r-sm / r-md / r-lg` plus the component-spec card and tile radii. */
internal val DsShapes = Shapes(
    extraSmall = RoundedCornerShape(DsRadius.Card),
    small = RoundedCornerShape(DsRadius.Sm),
    medium = RoundedCornerShape(DsRadius.Tile),
    large = RoundedCornerShape(DsRadius.Lg),
    extraLarge = RoundedCornerShape(DsSpace.Xxxl),
)

/**
 * Material slots mapped from DS tokens so stock M3 components (progress
 * indicators, switches, dialogs) sit inside the design system instead of next
 * to it.
 */
private fun DsColorScheme.toMaterialScheme() = darkColorScheme(
    primary = accent,
    onPrimary = ink,
    primaryContainer = glassStrong,
    onPrimaryContainer = accent,
    secondary = highlight,
    onSecondary = ink,
    tertiary = focus,
    onTertiary = ink,
    background = background,
    onBackground = text,
    surface = surface,
    onSurface = text,
    surfaceVariant = surfaceAlt,
    onSurfaceVariant = muted,
    surfaceTint = Color.Transparent,
    outline = controlBorder,
    outlineVariant = line,
    error = magenta,
    onError = ink,
    inverseSurface = text,
    inverseOnSurface = ink,
    inversePrimary = accent,
    scrim = background,
)
