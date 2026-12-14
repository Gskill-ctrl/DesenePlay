package com.deseneplay.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.sp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.DsStroke

/**
 * Page furniture: the mono [DsEyebrow], the [DsPageHeader] with its kicker /
 * display title / sub-line, the numbered [DsSectionHeader], and the
 * [DsProgressTrack] used by cards and continue-watching rows.
 */

/** `.eyebrow` — uppercase mono kicker with 2.1px tracking, in the accent. */
@Composable
fun DsEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    Text(
        text = text.uppercase(),
        style = Ds.type.eyebrow,
        color = color ?: Ds.colors.accent,
        modifier = modifier,
    )
}

/**
 * `.page-head` — the header of a top-level destination.
 *
 * @param kicker mono kicker above the title.
 * @param subtitle muted sub-line below it.
 */
@Composable
fun DsPageHeader(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DsSpace.Xl, vertical = DsSpace.Md),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        DsEyebrow(text = kicker, color = Ds.colors.muted)
        Text(text = title, style = MaterialTheme.typography.displaySmall, color = Ds.colors.text)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Ds.colors.muted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * Editorial section head: optional numbered tile, kicker, title, sub-line and a
 * trailing [DsTextButton].
 *
 * The numbered variant is the web-home "01–04" section rhythm; leave [number]
 * null for the plain `h2 + p` heading used elsewhere.
 */
@Composable
fun DsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    number: String? = null,
    kicker: String? = null,
    subtitle: String? = null,
    accent: Color? = null,
    linkLabel: String? = null,
    linkCount: String? = null,
    onLinkClick: (() -> Unit)? = null,
) {
    val tint = accent ?: Ds.colors.accent
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DsSpace.Md),
    ) {
        if (number != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(DsRadius.Md))
                    .background(Ds.colors.glass)
                    .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(DsRadius.Md)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                    color = tint,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (kicker != null) DsEyebrow(text = kicker, color = tint)
            Text(text = title, style = MaterialTheme.typography.headlineSmall, color = Ds.colors.text)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ds.colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (linkLabel != null && onLinkClick != null) {
            DsTextButton(
                label = linkLabel,
                count = linkCount,
                onClick = onLinkClick,
                accent = tint,
            )
        }
    }
}

/**
 * `.progress-track` — 3px track with an accent fill.
 *
 * @param fraction playback progress. Zero stays empty; any positive value is
 *   clamped to the visible minimum so a started episode always reads as started.
 */
@Composable
fun DsProgressTrack(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = Ds.colors.accent,
    track: Color = Ds.colors.glassLine,
) {
    val shape = RoundedCornerShape(DsRadius.Pill)
    val fill = if (fraction > 0f) fraction.coerceAtLeast(0.02f) else 0f
    Box(
        modifier = modifier
            .height(DsStroke.Progress)
            .clip(shape)
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fill.coerceAtMost(1f))
                .height(DsStroke.Progress)
                .clip(shape)
                .background(color),
        )
    }
}
