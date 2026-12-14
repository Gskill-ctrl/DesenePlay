package com.deseneplay.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel

/**
 * The DesenePlay colour palette, transcribed from
 * `deseneplay_design_system/report/deseneplay_design_system.json`.
 *
 * The site ships two palettes over one accent set:
 *
 * - [App] — the `mobile/future` tokens the phone app was originally built on
 *   (near-black surfaces, violet accent, cyan focus); kept as the documented
 *   app table, no longer the phone entry point's default.
 * - [Web] — the desktop/base tokens the legacy rail 10-foot UI is built on
 *   (`--bg: #0d0e15`).
 *
 * Nothing here is theme-scoped: seasonal and channel overlays live in
 * [DsSeason] / [DsChannelTint] and are resolved by [DsTheme] into a
 * [DsColorScheme]. Components read the scheme, never the raw palette.
 */
object DsColors {

    // ── Accent set — identical in both palettes ───────────────────────────────
    val Purple = Color(0xFFB49AFF)
    val PinkWeb = Color(0xFFF295CF)
    val GoldWeb = Color(0xFFF4CC80)
    val CyanWeb = Color(0xFF80CBEA)
    val GreenWeb = Color(0xFF85DCC3)

    val PurpleApp = Color(0xFFBBA9E9)
    val PinkApp = Color(0xFFFF90CC)
    val CyanApp = Color(0xFF72E5FF)
    val Magenta = Color(0xFFFF5FAE)
    val Amber = Color(0xFFFFD23F)
    val Lime = Color(0xFFA8F080)
    val FocusApp = Color(0xFF72E5FF)

    /**
     * The one focus hue, on every focusable in both shells.
     *
     * Focus is the viewer's cursor on a D-pad device, so it is a system signal,
     * not a brand surface. The audit measured four hues doing this job at once
     * (cyan nav, pink ticker, per-channel coral, amber toggle), which taught a
     * viewer nothing about where they were. This near-white reads on every fill
     * the app uses — black page, glass, channel tint, and the amber primary — so
     * no call site needs to pick a second colour to stay legible.
     */
    val FocusRing = Color(0xFFF5F7FF)

    // ── Broadcast skin signal stops (2026 UI-polish handoff) ──────────────────
    val SignalCyan = Color(0xFF55E0F0)
    val SignalPurple = Color(0xFF7B6CF6)
    val SignalPink = Color(0xFFFF7AB6)
    val BroadcastAccent2 = Color(0xFFE7C77B)

    // ── Channel themes (`channel_themes` in the report) ───────────────────────
    val Jetix = Color(0xFFEE9387)
    val JetixGlow = Color(0x19D86654)
    val CartoonNetwork = Color(0xFFE9D484)
    val CartoonNetworkGlow = Color(0x19DDBB45)
    val Minimax = Color(0xFF91D0B4)
    val MinimaxGlow = Color(0x1957B89A)
    val Boomerang = Color(0xFF8CBDE9)
    val BoomerangGlow = Color(0x19548FD1)

    // ── Component fills named by the component specs ──────────────────────────
    /** `.catalog-hero` body fill: `background: … #131923`. */
    val HeroFill = Color(0xFF131923)

    /**
     * The 2026 frames' pale periwinkle primary action fill (`#D7C9FF`): the one
     * CTA colour the handoff uses on the broadcast skin, on both canvases.
     */
    val CtaPeriwinkle = Color(0xFFD7C9FF)

    /** `.channel-tile`/`.channel-section` neutral tint, before a channel theme applies. */
    val ChannelTile = Color(0xFFD9C289)
    val ChannelTileGlow = Color(0xFFD9C212)

    // ── Hero tones (`.catalog-hero`, `.hero-tone-0/1/2`) ──────────────────────
    /** `.catalog-hero { --hero-glow: #557641 }` — the default tone. */
    val HeroGlow = Color(0xFF557641)

    /** `.hero-tone-1 { --hero-glow: #326d7c }`. */
    val HeroGlowTeal = Color(0xFF326D7C)

    /** `.hero-tone-2 { --hero-glow: #845242 }`. */
    val HeroGlowRust = Color(0xFF845242)

    /**
     * The hero tone for a hero seeded by [seed] (a show id or slug).
     *
     * The site tags each hero `.hero-tone-0/1/2` by hand; the app rotates the
     * same three tones off the title it is featuring, so a run of heroes keeps
     * the site's variety without a lookup table.
     */
    fun heroGlow(seed: String): Color = when (seed.sumOf { it.code } % 3) {
        0 -> HeroGlow
        1 -> HeroGlowTeal
        else -> HeroGlowRust
    }

    /**
     * `--kids-ring`: the six colours the site cycles around a kids-mode card
     * (`#ff7a59aa` … `#ff9ecfaa`).
     */
    val KidsRing = listOf(
        Color(0xAAFF7A59),
        Color(0xAA4EC3FF),
        Color(0xAAFFD23F),
        Color(0xAA8BE06B),
        Color(0xAAC98BFF),
        Color(0xAAFF9ECF),
    )
}

/**
 * A surface set. Two palettes ship — see [DsColors].
 *
 * @property accent interactive/brand accent (`--purple`).
 * @property highlight the `--accent` token, amber on mobile, violet on web.
 * @property focus focus ring and focus state (`--focus` / `--color-focus`).
 * @property ink text colour for content sitting on [accent].
 */
@Immutable
data class DsPalette(
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val panel: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val controlBorder: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassLine: Color,
    val accent: Color,
    val highlight: Color,
    val focus: Color,
    val ink: Color,
    val pink: Color,
    val gold: Color,
    val cyan: Color,
    val green: Color,
) {
    companion object {
        /** `mobile/future` tokens — the phone app palette. */
        val App = DsPalette(
            background = Color(0xFF050609),
            backgroundAlt = Color(0xFF0B0D17),
            surface = Color(0xFF10141D),
            surfaceAlt = Color(0xFF151B27),
            panel = Color(0xFF14141E),
            text = Color(0xFFF5F7FF),
            muted = Color(0xFFA8B3C7),
            line = Color(0x14FFFFFF),
            controlBorder = Color(0xFF77839A),
            glass = Color(0x0AFFFFFF),
            glassStrong = Color(0x12FFFFFF),
            glassLine = Color(0x1FFFFFFF),
            accent = DsColors.PurpleApp,
            highlight = DsColors.Amber,
            focus = DsColors.FocusApp,
            ink = Color(0xFF050609),
            pink = DsColors.PinkApp,
            gold = DsColors.GoldWeb,
            cyan = DsColors.CyanApp,
            green = DsColors.GreenWeb,
        )

        /** Desktop/base tokens — the palette the 10-foot UI reads. */
        val Web = DsPalette(
            background = Color(0xFF0D0E15),
            backgroundAlt = Color(0xFF0B0D17),
            surface = Color(0xFF171821),
            surfaceAlt = Color(0xFF1B2330),
            panel = Color(0xFF14141E),
            text = Color(0xFFF4F2F8),
            muted = Color(0xFF92939F),
            line = Color(0x12FFFFFF),
            controlBorder = Color(0xFF77839A),
            glass = Color(0x0FFFFFFF),
            glassStrong = Color(0x12FFFFFF),
            glassLine = Color(0x1FFFFFFF),
            accent = DsColors.Purple,
            highlight = DsColors.Purple,
            focus = DsColors.CyanWeb,
            ink = Color(0xFF0D0E15),
            pink = DsColors.PinkWeb,
            gold = DsColors.GoldWeb,
            cyan = DsColors.CyanWeb,
            green = DsColors.GreenWeb,
        )

        /**
         * The UI-polish handoff skin. Near-black ground, amber broadcast accent,
         * signal cyan/purple/pink for gradients. The skin both canvases render:
         * the 10-foot shell and, through [DesenePlayTheme], the phone.
         */
        val Broadcast = DsPalette(
            background = Color(0xFF050609),
            backgroundAlt = Color(0xFF0B0D17),
            surface = Color(0xFF10141D),
            surfaceAlt = Color(0xFF151B27),
            panel = Color(0xFF14141E),
            text = Color(0xFFF5F7FF),
            muted = Color(0xFFA8B3C7),
            line = Color(0x1FF5F7FF),
            controlBorder = Color(0xFF77839A),
            glass = Color(0x0FF5F7FF),
            glassStrong = Color(0x1AF5F7FF),
            glassLine = Color(0x33F5F7FF),
            accent = DsColors.Amber,
            highlight = DsColors.BroadcastAccent2,
            focus = DsColors.Amber,
            ink = Color(0xFF050609),
            pink = DsColors.SignalPink,
            gold = DsColors.Amber,
            cyan = DsColors.SignalCyan,
            green = Color(0xFF91D0B4),
        )
    }
}

/** Per-channel accent and glow, from the report's `channel_themes`. */
@Immutable
data class DsChannelTint(
    val accent: Color,
    val glow: Color,
) {
    companion object {
        val Jetix = DsChannelTint(DsColors.Jetix, DsColors.JetixGlow)
        val CartoonNetwork = DsChannelTint(DsColors.CartoonNetwork, DsColors.CartoonNetworkGlow)
        val Minimax = DsChannelTint(DsColors.Minimax, DsColors.MinimaxGlow)
        val Boomerang = DsChannelTint(DsColors.Boomerang, DsColors.BoomerangGlow)

        fun of(channel: Channel): DsChannelTint = when (channel) {
            Channel.Jetix -> Jetix
            Channel.CartoonNetwork -> CartoonNetwork
            Channel.Minimax -> Minimax
            Channel.Boomerang -> Boomerang
            Channel.Unknown -> DsChannelTint(DsColors.ChannelTile, DsColors.ChannelTileGlow)
        }

        /** Romanian display name for a channel — the DS copy deck's spelling. */
        fun displayName(channel: Channel): String = when (channel) {
            Channel.Jetix -> "Jetix"
            Channel.CartoonNetwork -> "Cartoon Network"
            Channel.Minimax -> "Minimax"
            Channel.Boomerang -> "Boomerang"
            Channel.Unknown -> "Altele"
        }
    }
}

/** The four site-wide seasonal overlays (`seasonal_themes`). */
enum class DsSeason {
    Default,
    Halloween,
    Craciun,
    Paste,
    Vara,
    ;

    /** The amber/cyan/pink accent overrides this season swaps in. */
    val palette: DsSeasonPalette
        get() = when (this) {
            Default -> DsSeasonPalette.Default
            Halloween -> DsSeasonPalette(
                amber = Color(0xFFFF8C1A),
                cyan = Color(0xFFC084FC),
                pink = Color(0xFFFF5FAE),
            )
            Craciun -> DsSeasonPalette(
                amber = Color(0xFFFFD700),
                cyan = Color(0xFF8FF0FF),
                pink = Color(0xFFFF4D4D),
            )
            Paste -> DsSeasonPalette(
                amber = Color(0xFFFFF4A3),
                cyan = Color(0xFFB3E5FF),
                pink = Color(0xFFFFB3C6),
            )
            Vara -> DsSeasonPalette(
                amber = Color(0xFFFFD23F),
                cyan = Color(0xFF72E5FF),
                pink = Color(0xFFFF8C1A),
            )
        }
}

/** One seasonal overlay: the accent swaps it applies. */
@Immutable
data class DsSeasonPalette(
    val amber: Color,
    val cyan: Color,
    val pink: Color,
) {
    companion object {
        val Default = DsSeasonPalette(
            amber = DsColors.Amber,
            cyan = DsColors.CyanApp,
            pink = DsColors.PinkApp,
        )
    }
}

/**
 * Themed colour slots. Built once per theme by [DsTheme]:
 * palette → seasonal overlay → channel overlay, in that order.
 */
@Immutable
data class DsColorScheme(
    val background: Color,
    val backgroundAlt: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val panel: Color,
    val ink: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val controlBorder: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassLine: Color,
    /** Pale primary CTA fill (`#D7C9FF`); the label sits on it in [ink]. */
    val cta: Color,
    val accent: Color,
    val highlight: Color,
    val focus: Color,
    val pink: Color,
    val cyan: Color,
    val gold: Color,
    val green: Color,
    val magenta: Color,
    val amber: Color,
    val lime: Color,
)

/** Palette → scheme, applying the seasonal overlay. */
internal fun DsPalette.toScheme(season: DsSeason): DsColorScheme {
    val overlay = season.palette
    return DsColorScheme(
        background = background,
        backgroundAlt = backgroundAlt,
        surface = surface,
        surfaceAlt = surfaceAlt,
        panel = panel,
        ink = ink,
        text = text,
        muted = muted,
        line = line,
        controlBorder = controlBorder,
        glass = glass,
        glassStrong = glassStrong,
        glassLine = glassLine,
        cta = DsColors.CtaPeriwinkle,
        accent = if (season == DsSeason.Default) accent else overlay.amber,
        highlight = highlight,
        // One focus hue, and the seasonal overlay does not touch it: a season
        // recolours the brand surfaces, never the pointer.
        focus = DsColors.FocusRing,
        pink = if (season == DsSeason.Default) pink else overlay.pink,
        cyan = if (season == DsSeason.Default) cyan else overlay.cyan,
        gold = gold,
        green = green,
        magenta = DsColors.Magenta,
        amber = if (season == DsSeason.Default) highlight else overlay.amber,
        lime = DsColors.Lime,
    )
}

/**
 * Age colouring from the DS accent set: green for the youngest, gold above.
 * Used by the age badge on every poster card and detail header.
 */
@Composable
fun AgeRating.badgeColor(): Color = when (this) {
    AgeRating.R3, AgeRating.R6 -> Ds.colors.lime
    AgeRating.R9, AgeRating.R12 -> Ds.colors.gold
    AgeRating.Unknown -> Ds.colors.muted
}

/** Seasonal scheme → channel scheme: the channel accent wins over the brand one. */
internal fun DsColorScheme.withChannel(channel: Channel?): DsColorScheme {
    if (channel == null || channel == Channel.Unknown) return this
    val tint = DsChannelTint.of(channel)
    return copy(accent = tint.accent)
}
