package com.deseneplay.ui.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.design.DsRadius

/**
 * Button variants, in the 2026 skin's one action language:
 *
 * - [Primary] — the pale periwinkle pill (`#D7C9FF`) with ink type.
 * - [Glass] — the pill: glass fill, hairline border, white label.
 *
 * Both are fully rounded, so a button reads the same on the phone and on the
 * 10-foot canvas. Call sites never name a colour.
 */
enum class DsButtonVariant { Primary, Glass }

/** Button metrics from the report's `components.button` spec. */
object DsButtonSpec {
    val MinHeight: Dp = 45.dp
    val PaddingX: Dp = 22.dp
    val PaddingY: Dp = 12.dp
    val ShapeRadius: Dp = 8.dp
    val IconGap: Dp = 9.dp

    /**
     * How far a button gives under a finger. Deliberately small: a thumb is on this
     * hundreds of times a session, and press feedback that is visible as movement
     * is press feedback that reads as slow. It answers the tap, nothing more.
     */
    const val PressScale: Float = 0.972f
}

/**
 * @param variant [DsButtonVariant.Primary] by default.
 * @param leadingIcon optional icon drawn before the label with the 9px gap.
 */
@Composable
fun DsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: DsButtonVariant = DsButtonVariant.Primary,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(DsRadius.Pill)
    // Press feedback in the layer, so a tap costs one draw transform and no
    // remeasure. Releasing is slower than pressing on purpose: the press should
    // feel like it lands, the release like it settles.
    val interactionSource = remember { MutableInteractionSource() }
    val pressed = interactionSource.collectIsPressedAsState().value
    val reducedMotion = LocalReducedMotion.current
    val sink = animateFloatAsState(
        targetValue = if (!reducedMotion && pressed) DsButtonSpec.PressScale else 1f,
        animationSpec = tween(if (pressed) 110 else DsMotion.FastMs, easing = DsMotion.EaseOut),
        label = "ds-button-press",
    )
    val pressModifier = Modifier.graphicsLayer {
        scaleX = sink.value
        scaleY = sink.value
    }
    val padding = PaddingValues(
        horizontal = DsButtonSpec.PaddingX,
        vertical = DsButtonSpec.PaddingY,
    )
    val body: @Composable RowScope.() -> Unit = {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(DsButtonSpec.IconGap))
        }
        content()
    }

    when (variant) {
        DsButtonVariant.Primary -> Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = modifier
                .defaultMinSize(minHeight = DsButtonSpec.MinHeight)
                .then(pressModifier),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Ds.colors.cta,
                contentColor = Ds.colors.ink,
                disabledContainerColor = Ds.colors.muted.copy(alpha = 0.12f),
                disabledContentColor = Ds.colors.muted,
            ),
            contentPadding = padding,
            content = body,
        )

        DsButtonVariant.Glass -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = modifier
                .defaultMinSize(minHeight = DsButtonSpec.MinHeight)
                .then(pressModifier),
            shape = shape,
            border = BorderStroke(1.dp, Ds.colors.glassLine),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Ds.colors.glass,
                contentColor = Ds.colors.text,
                disabledContainerColor = Ds.colors.glass.copy(alpha = 0.5f),
                disabledContentColor = Ds.colors.muted,
            ),
            contentPadding = padding,
            content = body,
        )
    }
}

/**
 * `.series-desc-toggle` — the bare inline action the site uses to expand and
 * collapse long copy: no fill, no border, gold label, underlined while pressed.
 */
@Composable
fun DsTextToggle(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Text(
        text = text,
        style = Ds.type.bodySm,
        color = Ds.colors.gold,
        textDecoration = if (pressed) TextDecoration.Underline else null,
        modifier = modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        ),
    )
}

/**
 * The inline `.text-link`: 14px, weight 550, "label · count →".
 *
 * @param count optional trailing count (the site's "Toate desenele · 12").
 * @param accent link colour; the brand accent by default.
 */
@Composable
fun DsTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: String? = null,
    accent: Color? = null,
) {
    val tint = accent ?: Ds.colors.accent
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = tint),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = count?.let { "$label · $it →" } ?: "$label →",
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}
