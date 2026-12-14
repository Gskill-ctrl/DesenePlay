package com.deseneplay.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The phone bottom-navigation glyph set.
 *
 * All five come from one Iconify collection (lucide), fetched with the
 * `better-icons` skill rather than drawn by hand:
 *
 * ```
 * better-icons search house|tv|star|grid|ellipsis --prefix lucide
 * better-icons get lucide:house        # and the other four
 * ```
 *
 * They share the 24×24 optical box, a 2 px stroke and round caps and joins, so
 * the bar reads as one set. The path data is the collection's, transcribed into
 * `ImageVector` — `fill = null` because these are outline glyphs, and the
 * three-dot glyph is filled because lucide draws it as dots, not strokes.
 */
object NavIcons {

    /** Acasă — `lucide:house`. */
    val Home: ImageVector = navGlyph(
        "NavHome",
        "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
    )

    /** Canale — `lucide:tv-minimal`. */
    val Channels: ImageVector = navGlyph(
        "NavChannels",
        "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
        "M7 21h10",
    )

    /** Colecții — `lucide:star`. */
    val Collections: ImageVector = navGlyph(
        "NavCollections",
        "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.12 2.12 0 0 0 1.595 1.16l5.166.756a.53.53 0 " +
            "0 1 .294.904l-3.736 3.638a2.12 2.12 0 0 0-.611 1.878l.882 5.14a.53.53 0 0 1-.771.56l-4.618-2.428a2.12 " +
            "2.12 0 0 0-1.973 0L6.396 21.01a.53.53 0 0 1-.77-.56l.881-5.139a2.12 2.12 0 0 0-.611-1.879L2.16 " +
            "9.795a.53.53 0 0 1 .294-.906l5.165-.755a2.12 2.12 0 0 0 1.597-1.16z",
    )

    /** Grila — `lucide:grid-3x3`. */
    val Grid: ImageVector = navGlyph(
        "NavGrid",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
        "M3 9h18M3 15h18M9 3v18m6-18v18",
    )

    /** Overflow — `lucide:ellipsis`, drawn as the collection's three dots. */
    val More: ImageVector = ImageVector.Builder(
        name = "NavMore",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        group {
            addFilledDot("M3.6 12a1.4 1.4 0 1 0 2.8 0 1.4 1.4 0 1 0-2.8 0Z")
            addFilledDot("M10.6 12a1.4 1.4 0 1 0 2.8 0 1.4 1.4 0 1 0-2.8 0Z")
            addFilledDot("M17.6 12a1.4 1.4 0 1 0 2.8 0 1.4 1.4 0 1 0-2.8 0Z")
        }
    }.build()
}

/** One outline glyph: stroke only, 2 px, round caps and joins. */
private fun navGlyph(name: String, vararg pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        group {
            pathData.forEach { data ->
                addPath(
                    fill = null,
                    fillAlpha = 1f,
                    stroke = SolidColor(Color.Black),
                    strokeAlpha = 1f,
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    strokeLineMiter = 1f,
                    pathFillType = PathFillType.NonZero,
                    pathData = PathParser().parsePathString(data).toNodes(),
                )
            }
        }
    }.build()

private fun ImageVector.Builder.addFilledDot(data: String) {
    addPath(
        fill = SolidColor(Color.Black),
        fillAlpha = 1f,
        stroke = null,
        strokeAlpha = 1f,
        strokeLineWidth = 1f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        strokeLineMiter = 1f,
        pathFillType = PathFillType.NonZero,
        pathData = PathParser().parsePathString(data).toNodes(),
    )
}
