package com.deseneplay.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsRadius

/**
 * The site's glass panel: 4–12% white fill behind one hairline border.
 *
 * Compose's `Modifier.blur` blurs the composable and its children rather than
 * the backdrop, so the surface is drawn as translucent fill + border — the same
 * reduction the website falls back to under `prefers-reduced-motion`.
 */
@Composable
private fun Modifier.dsGlass(
    shape: Shape,
    color: Color,
    line: Color,
    borderWidth: Dp,
): Modifier = this
    .background(color, shape)
    .then(
        if (borderWidth > 0.dp) Modifier.border(borderWidth, line, shape) else Modifier,
    )

/**
 * @param shape corner treatment; defaults to the 26px large radius.
 * @param color fill; defaults to the palette's `--glass`.
 * @param borderWidth hairline width; `0.dp` drops the border entirely.
 */
@Composable
fun DsGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(DsRadius.Lg),
    color: Color = Ds.colors.glass,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.dsGlass(shape, color, Ds.colors.glassLine, borderWidth),
        content = content,
    )
}

/**
 * Glass fill + hairline border as a modifier, for content that owns its own
 * layout (rows, sliders, clickable list items).
 *
 * @param shape corner treatment; defaults to the 26px large radius.
 */
@Composable
fun Modifier.dsGlassBackground(
    shape: Shape = RoundedCornerShape(DsRadius.Lg),
    color: Color = Ds.colors.glass,
    borderColor: Color = Ds.colors.glassLine,
): Modifier = dsGlass(shape, color, borderColor, 1.dp)
