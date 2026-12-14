package com.deseneplay.ui.design

import android.content.res.AssetManager
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The DesenePlay type system.
 *
 * The site runs two ramps over one scale (`report.design_system.typography`):
 *
 * - [DsRamp.App] — the `mobile` pair: Bebas Neue for the editorial voice,
 *   Nunito for reading, JetBrains Mono for eyebrows.
 * - [DsRamp.TenFoot] — the 10-foot ramp: Outfit for display, Nunito for
 *   reading, JetBrains Mono for kickers.
 *
 * Both ramps expose the report's style names ([displayXl] … [button]); the TV
 * screens additionally use the short aliases ([hero], [sectionTitle],
 * [cardTitle], [bodyCopy], [kicker], [pill]).
 */

/** Which type ramp a [DsTheme] resolves. */
enum class DsRamp { App, TenFoot, Broadcast }

/** The three families a ramp needs. */
@Immutable
class DsFonts(
    val display: FontFamily,
    val body: FontFamily,
    val mono: FontFamily,
)

/**
 * One resolved type ramp. Instances come from [dsTypeOf]; read them through
 * `Ds.type` rather than constructing them in a screen.
 */
@Immutable
class DsType internal constructor(
    val ramp: DsRamp,
    val displayXl: TextStyle,
    val displayLg: TextStyle,
    val displayMd: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val titleLg: TextStyle,
    val titleMd: TextStyle,
    val titleSm: TextStyle,
    val body: TextStyle,
    val bodySm: TextStyle,
    val meta: TextStyle,
    val eyebrow: TextStyle,
    val tag: TextStyle,
    val button: TextStyle,
    /** Material slots built from this ramp, so stock M3 components match. */
    val material: Typography,
) {
    // ── 10-foot aliases: the names the TV kit uses ───────────────────────────
    val hero: TextStyle get() = displayXl
    val heroMedium: TextStyle get() = displayLg
    val sectionTitle: TextStyle get() = displayMd
    val cardTitle: TextStyle get() = titleSm
    val bodyCopy: TextStyle get() = bodySm
    val kicker: TextStyle get() = eyebrow
    val pill: TextStyle get() = tag
}

// ─────────────────────────────────────────────────────────────
// Font loading
// ─────────────────────────────────────────────────────────────

private fun bebasNeue(assets: AssetManager) = FontFamily(
    Font("fonts/bebas-neue.ttf", assets, FontWeight.Normal),
)

private fun nunito(assets: AssetManager) = FontFamily(
    Font("fonts/nunito-regular.ttf", assets, FontWeight.Normal),
    Font("fonts/nunito-regular.ttf", assets, FontWeight.Medium),
    Font("fonts/nunito-regular.ttf", assets, FontWeight.SemiBold),
    Font("fonts/nunito-regular.ttf", assets, FontWeight.Bold),
)

private fun mono(assets: AssetManager) = FontFamily(
    Font("fonts/jetbrains-mono.ttf", assets, FontWeight.Normal, FontStyle.Normal),
    Font("fonts/jetbrains-mono.ttf", assets, FontWeight.Bold, FontStyle.Normal),
)

private fun outfit(assets: AssetManager) = FontFamily(
    Font("fonts/outfit.ttf", assets, FontWeight.Normal),
    Font("fonts/outfit.ttf", assets, FontWeight.Medium),
    Font("fonts/outfit.ttf", assets, FontWeight.SemiBold),
    Font("fonts/outfit.ttf", assets, FontWeight.Bold),
)

/** Resolve a ramp against the bundled font assets. */
fun dsTypeOf(ramp: DsRamp, assets: AssetManager): DsType = when (ramp) {
    DsRamp.App -> appType(
        DsFonts(display = bebasNeue(assets), body = nunito(assets), mono = mono(assets)),
    )
    DsRamp.TenFoot -> tenFootType(
        DsFonts(display = outfit(assets), body = nunito(assets), mono = mono(assets)),
    )
    DsRamp.Broadcast -> broadcastType(
        DsFonts(display = bebasNeue(assets), body = nunito(assets), mono = mono(assets)),
    )
}

// ─────────────────────────────────────────────────────────────
// Ramps
// ─────────────────────────────────────────────────────────────

/**
 * `mobile` ramp: Bebas Neue display at 44/38/32, Nunito reading sizes at
 * 16/14/12, JetBrains Mono eyebrows at 11 with 2px tracking.
 */
private fun appType(fonts: DsFonts): DsType {
    val display = fonts.display
    val body = fonts.body
    val mono = fonts.mono
    return DsType(
        ramp = DsRamp.App,
        displayXl = displayStyle(display, 44, -1.0f),
        displayLg = displayStyle(display, 38, -0.8f),
        displayMd = displayStyle(display, 32, -0.6f),
        h1 = displayStyle(display, 30, -0.4f),
        h2 = displayStyle(display, 26, -0.3f),
        h3 = displayStyle(display, 22, -0.2f),
        titleLg = textStyle(body, FontWeight.SemiBold, 20, 26, -0.2f),
        titleMd = textStyle(body, FontWeight.SemiBold, 17, 24, -0.1f),
        titleSm = textStyle(body, FontWeight.SemiBold, 15, 21),
        body = textStyle(body, FontWeight.Normal, 16, 26),
        bodySm = textStyle(body, FontWeight.Normal, 14, 22),
        meta = textStyle(body, FontWeight.Normal, 12, 18, 0.1f),
        eyebrow = textStyle(mono, FontWeight.Bold, 11, 14, 2f),
        tag = textStyle(body, FontWeight.Bold, 10, 14, 0.2f),
        button = textStyle(body, FontWeight.Bold, 15, 20, 0.1f),
        material = appMaterial(fonts),
    )
}

/** App-ramp Material slots, so stock M3 components inherit the scale. */
private fun appMaterial(fonts: DsFonts): Typography {
    val display = fonts.display
    val body = fonts.body
    return Typography(
        displayLarge = displayStyle(display, 44, -1.0f),
        displayMedium = displayStyle(display, 38, -0.8f),
        displaySmall = displayStyle(display, 32, -0.6f),
        headlineLarge = displayStyle(display, 30, -0.4f),
        headlineMedium = displayStyle(display, 26, -0.3f),
        headlineSmall = displayStyle(display, 22, -0.2f),
        titleLarge = textStyle(body, FontWeight.SemiBold, 20, 26, -0.2f),
        titleMedium = textStyle(body, FontWeight.SemiBold, 17, 24, -0.1f),
        titleSmall = textStyle(body, FontWeight.SemiBold, 15, 21),
        bodyLarge = textStyle(body, FontWeight.Normal, 16, 26),
        bodyMedium = textStyle(body, FontWeight.Normal, 14, 22),
        bodySmall = textStyle(body, FontWeight.Normal, 12, 18, 0.1f),
        labelLarge = textStyle(body, FontWeight.Bold, 15, 20, 0.1f),
        labelMedium = textStyle(body, FontWeight.SemiBold, 12, 16, 0.2f),
        labelSmall = textStyle(body, FontWeight.Bold, 11, 14, 0.4f),
    )
}

/**
 * 10-foot ramp: billboard 48, screen title 32, card title 20, body 18,
 * kicker 13. On the 960 x 540 dp TV canvas one dp is two physical pixels at
 * 1080p, so 18 sp body is 36 px on the panel — the lean-back reading size.
 *
 * No style is below 13 sp, and the reading styles sit at a 17–18 sp floor.
 */
private fun tenFootType(fonts: DsFonts): DsType {
    val display = fonts.display
    val body = fonts.body
    val mono = fonts.mono
    return DsType(
        ramp = DsRamp.TenFoot,
        displayXl = displayStyle(display, 48, -2.0f, FontWeight.Bold),
        displayLg = displayStyle(display, 40, -1.2f, FontWeight.Bold),
        displayMd = displayStyle(display, 32, -0.4f, FontWeight.SemiBold),
        h1 = displayStyle(display, 48, -2.0f, FontWeight.Bold),
        h2 = displayStyle(display, 40, -1.2f, FontWeight.Bold),
        h3 = displayStyle(display, 32, -0.4f, FontWeight.SemiBold),
        titleLg = displayStyle(display, 24, -0.2f, FontWeight.SemiBold),
        titleMd = displayStyle(display, 22, 0f, FontWeight.SemiBold),
        titleSm = displayStyle(display, 20, 0f, FontWeight.SemiBold),
        body = textStyle(body, FontWeight.Normal, 18, 26),
        bodySm = textStyle(body, FontWeight.Normal, 17, 24),
        meta = textStyle(body, FontWeight.Normal, 14, 20, 0.1f),
        eyebrow = textStyle(mono, FontWeight.Bold, 13, 18, 1.8f),
        tag = textStyle(body, FontWeight.Bold, 14, 19),
        button = textStyle(body, FontWeight.Bold, 18, 24, 0.1f),
        material = Typography(
            displayLarge = displayStyle(display, 48, -2.0f, FontWeight.Bold),
            displayMedium = displayStyle(display, 40, -1.2f, FontWeight.Bold),
            headlineMedium = displayStyle(display, 32, -0.4f, FontWeight.SemiBold),
            titleMedium = displayStyle(display, 20, 0f, FontWeight.SemiBold),
            bodyMedium = textStyle(body, FontWeight.Normal, 17, 24),
            bodySmall = textStyle(body, FontWeight.Normal, 14, 20, 0.1f),
            labelMedium = textStyle(body, FontWeight.Bold, 14, 19),
            labelSmall = textStyle(mono, FontWeight.Bold, 13, 18, 1.8f),
        ),
    )
}

/**
 * Broadcast ramp for the 2026 UI-polish skin.
 *
 * Bebas Neue billboards, Nunito reading, JetBrains Mono kickers. The handoff's
 * 1920-wide desktop scale is lifted to a 10-foot one: 18 sp reading copy,
 * 17 sp secondary, 13 sp kickers and 19 sp CTA labels on the 540 dp-tall
 * canvas, so every line survives a three-metre viewing distance.
 */
private fun broadcastType(fonts: DsFonts): DsType {
    val display = fonts.display
    val body = fonts.body
    val mono = fonts.mono
    return DsType(
        ramp = DsRamp.Broadcast,
        displayXl = displayStyle(display, 58, 0.4f),
        displayLg = displayStyle(display, 44, 0.4f),
        displayMd = displayStyle(display, 32, 0.6f),
        h1 = displayStyle(display, 52, 0.4f),
        h2 = displayStyle(display, 40, 0.4f),
        h3 = displayStyle(display, 32, 0.4f),
        titleLg = textStyle(body, FontWeight.Black, 24, 30),
        titleMd = textStyle(body, FontWeight.Black, 21, 27),
        titleSm = textStyle(body, FontWeight.Black, 19, 25),
        body = textStyle(body, FontWeight.SemiBold, 18, 27, 0.05f),
        bodySm = textStyle(body, FontWeight.SemiBold, 17, 25, 0.05f),
        meta = textStyle(body, FontWeight.SemiBold, 14, 20, 0.1f),
        eyebrow = textStyle(mono, FontWeight.Bold, 13, 18, 1.8f),
        tag = textStyle(body, FontWeight.Bold, 15, 20, 0.1f),
        button = textStyle(body, FontWeight.Black, 19, 25, 0.1f),
        material = Typography(
            displayLarge = displayStyle(display, 58, 0.4f),
            displayMedium = displayStyle(display, 44, 0.4f),
            headlineMedium = displayStyle(display, 32, 0.6f),
            titleMedium = textStyle(body, FontWeight.Black, 19, 25),
            bodyMedium = textStyle(body, FontWeight.SemiBold, 17, 25),
            bodySmall = textStyle(body, FontWeight.SemiBold, 14, 20),
            labelMedium = textStyle(body, FontWeight.Black, 19, 25),
            labelSmall = textStyle(mono, FontWeight.Bold, 13, 18, 1.8f),
        ),
    )
}

// ─────────────────────────────────────────────────────────────
// Constructors
// ─────────────────────────────────────────────────────────────

/** Display style: size and line height move together, as on the site. */
private fun displayStyle(
    family: FontFamily,
    size: Int,
    tracking: Float,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = size.sp,
    letterSpacing = tracking.sp,
)

private fun textStyle(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    tracking: Float = 0f,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp,
)
