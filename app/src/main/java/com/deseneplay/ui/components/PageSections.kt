package com.deseneplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.DsStroke

/**
 * Home-only compositions built from design-system primitives.
 *
 * [QuickCard] is the wireframe's "entry card" (icon tile + title + one-line
 * description) and [RailIndexCard] the numbered card in the "Ce redescoperim
 * azi?" discovery rail.
 */

@Composable
fun QuickCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Ds.colors.accent,
) {
    val colors = Ds.colors
    val shape = RoundedCornerShape(DsRadius.Md)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.glass, shape)
            .border(DsStroke.Hairline, colors.line, shape)
            .clickable(onClick = onClick)
            .padding(DsSpace.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DsSpace.Md),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(DsRadius.Sm))
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(DsSpace.Xl),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun RailIndexCard(
    index: Int,
    title: String,
    subtitle: String = "",
    progressFraction: Float? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Ds.colors.accent,
) {
    val colors = Ds.colors
    val shape = RoundedCornerShape(DsRadius.Md)
    Box(
        modifier = modifier
            .width(292.dp)
            .height(142.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.glassStrong, colors.glass)))
            .border(DsStroke.Hairline, colors.line, shape)
            .clickable(onClick = onClick)
            .padding(DsSpace.Lg),
    ) {
        Text(
            text = "%02d".format(index),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 46.sp),
            color = accent.copy(alpha = 0.72f),
            modifier = Modifier.align(Alignment.TopEnd),
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart),
            verticalArrangement = Arrangement.spacedBy(DsSpace.Xxxs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (progressFraction != null && progressFraction > 0.01f) {
                Spacer(Modifier.height(DsStroke.Progress))
                com.deseneplay.ui.design.components.DsProgressTrack(
                    fraction = progressFraction,
                    color = accent,
                    track = colors.line,
                )
            }
        }
    }
}
