package com.deseneplay.ui.tvx

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deseneplay.ui.design.Ds

/**
 * The 10-foot component kit.
 *
 * Everything here is d-pad-first: focus comes from [TvxFocusCard], colours from
 * [Ds], type from Ds.type. No touch-only affordances.
 */

@Composable
fun TvxKicker(text: String, color: Color = Ds.colors.muted, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = Ds.type.meta.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
        color = color,
        modifier = modifier,
    )
}

enum class TvxButtonVariant { Primary, Secondary }

@Composable
fun TvxButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    variant: TvxButtonVariant = TvxButtonVariant.Primary,
    accent: Color = Ds.colors.accent,
) {
    val primary = variant == TvxButtonVariant.Primary
    TvxFocusCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        // An amber button needs a light ring: an amber ring on an amber fill
        // would erase the focus state.
        focusColor = Ds.colors.focus,
        focusedScale = 1.04f,
        baseColor = if (primary) accent else Ds.colors.glass,
    ) { _ ->
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = if (primary) Ds.colors.background else Ds.colors.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = label,
                style = Ds.type.button,
                color = if (primary) Ds.colors.background else Ds.colors.text,
            )
        }
    }
}

@Composable
fun TvxProgressBar(
    fraction: Float,
    color: Color = Ds.colors.accent,
    modifier: Modifier = Modifier,
    track: Color = Ds.colors.glassLine,
    height: Dp = 3.dp,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                .clip(RoundedCornerShape(999.dp))
                .background(color),
        )
    }
}

/**
 * End-of-episode "next up" card for the player.
 *
 * A stream that reaches its end with another episode queued should not park on
 * a still frame: the card drains its countdown and the player advances on its
 * own, while the primary action advances immediately and "Anulează" leaves the
 * viewer on the last frame with the transport row still available.
 *
 * The two actions are the same call the player makes for the remote's next key,
 * so there is one advance path rather than three.
 *
 * @param secondsLeft whole seconds until the automatic advance.
 * @param totalSeconds the countdown's starting value, for the drain track.
 */
@Composable
fun TvxNextUpCard(
    nextEpisodeLabel: String,
    secondsLeft: Int,
    totalSeconds: Int,
    onPlayNow: () -> Unit,
    onDismiss: () -> Unit,
    primaryFocus: FocusRequester,
    modifier: Modifier = Modifier,
    width: Dp = 460.dp,
    accent: Color = Ds.colors.accent,
) {
    Box(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(16.dp))
            .background(Ds.colors.panel.copy(alpha = 0.94f))
            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(16.dp))
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TvxKicker("Urmează", accent)
            Text(
                text = nextEpisodeLabel,
                style = Ds.type.sectionTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TvxProgressBar(
                fraction = secondsLeft / totalSeconds.coerceAtLeast(1).toFloat(),
                color = accent,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = if (secondsLeft > 0) "Se redă automat în ${secondsLeft}s" else "Se redă…",
                style = Ds.type.bodyCopy,
                color = Ds.colors.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvxButton(
                    label = "Redă acum",
                    onClick = onPlayNow,
                    modifier = Modifier.focusRequester(primaryFocus),
                    accent = accent,
                )
                TvxButton(
                    label = "Anulează",
                    onClick = onDismiss,
                    variant = TvxButtonVariant.Secondary,
                )
            }
        }
    }
}

@Composable
fun TvxSearchKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    TvxFocusCard(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(10.dp),
        focusColor = Ds.colors.focus,
        focusedScale = 1.06f,
        baseColor = Ds.colors.glass,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = Ds.colors.text, modifier = Modifier.size(22.dp))
            } else {
                Text(text = label, style = Ds.type.cardTitle)
            }
        }
    }
}

@Composable
fun TvxEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.padding(vertical = 40.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = title, style = Ds.type.sectionTitle)
        Text(text = message, style = Ds.type.bodyCopy)
        action?.invoke()
    }
}

@Composable
fun TvxLoading(label: String = "Se încarcă…", modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            tint = Ds.colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Text(text = label, style = Ds.type.bodyCopy)
    }
}
