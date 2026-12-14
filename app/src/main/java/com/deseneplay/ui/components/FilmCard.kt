package com.deseneplay.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show
import com.deseneplay.domain.models.ShowType
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.badgeColor
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsColors
import com.deseneplay.ui.design.DsElevation
import com.deseneplay.ui.design.DsLayout
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.LocalLightweightGraphics
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.design.components.DsBadge
import com.deseneplay.ui.design.components.DsBadgeTone
import com.deseneplay.ui.design.components.DsShimmer
import com.deseneplay.ui.design.DesenePlayTheme

/**
 * `.film-card` — the poster card.
 *
 * Art at the desktop/mobile aspect, hairline glass border, an accent glow on
 * hover/focus, the age badge top-left, the episode count bottom-right and the
 * fading play button from the site's hover state.
 *
 * @param kidsMode draws the rotating rainbow ring the site uses to frame kids
 *   content.
 * @param lightweightGraphics drops the blur/shadow pass for TV and low-end
 *   devices, where a shadow per card costs more than it reads.
 */
@Composable
fun FilmCard(
    show: Show,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kidsMode: Boolean = false,
    lightweightGraphics: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val active = isHovered || isFocused

    // The stored preference and the per-call override collapse into one answer.
    // Without this the Settings toggle had no effect on any card.
    val lightweight = lightweightGraphics || LocalLightweightGraphics.current
    val reducedMotion = LocalReducedMotion.current

    val isMobile = LocalConfiguration.current.screenWidthDp < DsLayout.MobileWidthDp
    // Read inside `graphicsLayer` below so the hover tween re-draws the card
    // instead of recomposing it every frame.
    val scale = animateFloatAsState(
        targetValue = if (active && !reducedMotion) DsMotion.HoverScale else 1f,
        animationSpec = DsMotion.easeOut(DsMotion.FastMs),
        label = "film-card-scale",
    )
    val colors = Ds.colors
    val channel = DsChannelTint.of(show.channel)
    val glow = if (kidsMode) colors.magenta else colors.accent
    val shape = RoundedCornerShape(DsRadius.Card)

    Box(modifier = modifier.padding(DsSpace.Xxs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .then(
                    // A 26dp shadow per card is expensive on TV GPUs, so the
                    // lightweight path keeps the ring and drops the shadow.
                    if (!lightweight) {
                        Modifier.shadow(
                            elevation = if (active) DsElevation.Hover else DsElevation.Level0,
                            shape = shape,
                            clip = false,
                            spotColor = glow.copy(alpha = 0.65f),
                            ambientColor = colors.cyan.copy(alpha = 0.25f),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(if (kidsMode && !lightweight && !reducedMotion) 3.dp else 0.dp)
                .clip(shape)
                .background(colors.surface)
                .border(
                    width = 1.dp,
                    color = if (active) glow.copy(alpha = 0.55f) else colors.line,
                    shape = shape,
                )
                .hoverable(interactionSource = interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        ) {
            if (kidsMode && !lightweight && !reducedMotion) {
                KidsRainbowRing(modifier = Modifier.matchParentSize())
            }
            Column {
                CardArt(show = show, isMobile = isMobile)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DsSpace.Sm, vertical = DsSpace.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpace.Xxs),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(channel.accent),
                    )
                    Text(
                        text = show.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        ),
                        color = colors.text,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val playAlpha by animateFloatAsState(
                targetValue = if (active && !reducedMotion) 1f else 0f,
                animationSpec = DsMotion.easeOut(DsMotion.QuickMs),
                label = "film-card-play",
            )
            if (playAlpha > 0f) {
                IconButton(
                    onClick = onClick,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(42.dp)
                        .graphicsLayer { alpha = playAlpha }
                        .background(colors.glassStrong, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play ${show.title}",
                        tint = colors.text,
                    )
                }
            }
        }
    }
}

/** `.card-art` plus the overlay badges and the readability scrim. */
@Composable
private fun CardArt(show: Show, isMobile: Boolean) {
    val colors = Ds.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(
                if (isMobile) DsLayout.CardAspectMobile else DsLayout.CardAspect,
            )
            .background(colors.surfaceAlt),
    ) {
        // Coil resolves an empty model to a null request, which used to throw on
        // resource-constrained devices (Chromecast, TV).
        val effectiveImagePath = show.imagePath.ifEmpty { "deseneplay://poster-placeholder" }
        SubcomposeAsyncImage(
            model = effectiveImagePath,
            contentDescription = show.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            loading = { DsShimmer(modifier = Modifier.fillMaxSize()) },
            error = { DsShimmer(modifier = Modifier.fillMaxSize()) },
        )

        // Readability scrim for the badges.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.35f),
                        ),
                    ),
                ),
        )

        DsBadge(
            text = show.ageRating.label,
            tone = DsBadgeTone.Glass,
            color = show.ageRating.badgeColor(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(DsSpace.Xs),
        )

        if (show.episodeCount > 0) {
            DsBadge(
                text = "${show.episodeCount} ep.",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(DsSpace.Xs),
            )
        }
    }
}

/** Rotating conic rainbow border drawn behind the card content. */
@Composable
private fun KidsRainbowRing(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "rainbow")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Restart),
        label = "rainbow-angle",
    )
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .background(
                // `--kids-ring`'s six stops; the first one closes the sweep so
                // the rotation has no visible seam.
                Brush.sweepGradient(DsColors.KidsRing + DsColors.KidsRing.first()),
                RoundedCornerShape(DsRadius.Card),
            ),
    )
}

@Preview
@Composable
private fun FilmCardPreview() {
    val show = Show(
        id = "1", title = "Code Lyoko", year = 2003, channel = Channel.Jetix,
        ageRating = AgeRating.R6, genre = "Action", description = "",
        imagePath = "", slug = "code-lyoko", type = ShowType.Series,
        published = true, episodeCount = 97,
    )
    DesenePlayTheme {
        Box(Modifier.fillMaxSize().background(Ds.colors.background)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(DsSpace.Lg),
                verticalArrangement = Arrangement.spacedBy(DsSpace.Lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FilmCard(show = show, onClick = {})
                FilmCard(show = show, onClick = {}, kidsMode = true)
            }
        }
    }
}
