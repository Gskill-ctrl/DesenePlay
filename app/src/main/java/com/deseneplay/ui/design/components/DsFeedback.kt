package com.deseneplay.ui.design.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace

/**
 * Loading and empty states.
 *
 * `.loading-state` (spinner + label), `.empty-state` (dashed panel with a
 * centred title/body/action) and the branded shimmer wipe the app uses for
 * poster skeletons.
 */

/**
 * `.loader` — 24px ring, transparent except for an accent quarter, spinning
 * once per second.
 *
 * @param label optional muted caption shown next to the ring.
 */
@Composable
fun DsLoader(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DsSpace.Md),
    ) {
        CircularProgressIndicator(
            color = Ds.colors.accent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(24.dp),
        )
        if (label != null) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = Ds.colors.muted)
        }
    }
}

/** `.loading-state` — full-height centred [DsLoader]. */
@Composable
fun DsLoadingState(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        DsLoader(label = label)
    }
}

/**
 * `.empty-state` — dashed hairline panel, centred copy and an optional action.
 *
 * @param kicker optional mono kicker above the title.
 * @param action optional call to action, usually a [DsButton].
 */
@Composable
fun DsEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    kicker: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
    val line = Ds.colors.line
    Column(
        modifier = modifier
            .padding(DsSpace.Xl)
            .drawBehind {
                drawRoundRect(
                    color = line,
                    cornerRadius = CornerRadius(DsRadius.Sm.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
                )
            }
            .padding(horizontal = DsSpace.Xxl, vertical = DsSpace.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DsSpace.Xs),
    ) {
        if (kicker != null) DsEyebrow(text = kicker, color = Ds.colors.accent)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = Ds.colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Ds.colors.muted,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(DsSpace.Md))
            action()
        }
    }
}

/**
 * Branded shimmer used by poster/hero skeletons: a highlight that wipes across
 * the surface on the `--duration-slow` cadence.
 */
@Composable
fun DsShimmer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ds-shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(DsMotion.SlowMs * 2, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ds-shimmer-sweep",
    )
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(Ds.colors.background, Ds.colors.glassStrong, Ds.colors.background),
                start = Offset(progress * 1000f, 0f),
                end = Offset(progress * 1000f + 400f, 400f),
            ),
        ),
    )
}
