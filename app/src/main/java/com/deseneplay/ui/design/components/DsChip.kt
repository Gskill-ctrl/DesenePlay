package com.deseneplay.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds

/**
 * Small type-bearing surfaces from the design system: the filter [DsChip], the
 * overlay [DsBadge] and the metadata [DsMetaChip].
 */

/**
 * `.chip` — filter pill with a 7px radius.
 *
 * Inactive: hairline border, muted label. Active: 8.6% accent fill, 33% accent
 * border, accent label. Hover/focus brightens the border only.
 */
@Composable
fun DsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val tint = accent ?: Ds.colors.accent
    val shape = RoundedCornerShape(7.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.086f) else Ds.colors.glass.copy(alpha = 0.25f))
            .border(
                width = 1.dp,
                color = if (selected) tint.copy(alpha = 0.333f) else Ds.colors.line,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) tint else Ds.colors.muted,
            maxLines = 1,
        )
    }
}

/**
 * `.card-tag` / badge — the small overlay pill used for age ratings, counts and
 * durations.
 *
 * @param tone [DsBadgeTone.Glass] (default) or [DsBadgeTone.Accent].
 */
enum class DsBadgeTone { Glass, Accent }

@Composable
fun DsBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: DsBadgeTone = DsBadgeTone.Glass,
    color: Color? = null,
) {
    val background = when (tone) {
        DsBadgeTone.Glass -> color ?: Ds.colors.background.copy(alpha = 0.66f)
        DsBadgeTone.Accent -> Ds.colors.accent
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = Ds.type.tag,
            color = if (tone == DsBadgeTone.Accent || color != null) Ds.colors.ink else Ds.colors.text,
            maxLines = 1,
        )
    }
}

/**
 * The hero's metadata chip (report `components.catalog_hero.metadata`):
 * 12px type on a 3%-white field with a 5px radius.
 */
@Composable
fun DsMetaChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color?.copy(alpha = 0.16f) ?: Ds.colors.glassStrong.copy(alpha = 0.33f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color ?: Ds.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
