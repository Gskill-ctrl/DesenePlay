package com.deseneplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsColors
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.components.DsButton
import com.deseneplay.ui.design.components.DsButtonVariant
import com.deseneplay.ui.design.components.DsMetaChip

/**
 * `.catalog-hero` — the editorial hero: title, metadata chips, description and
 * the two CTAs, over the channel's radial glow.
 *
 * The site's 618px hero collapses to a 220px card at phone width; the layering
 * order and the glow stay the same.
 */
@Composable
fun CatalogHero(
    show: Show,
    modifier: Modifier = Modifier,
    onWatch: () -> Unit,
    onAddToList: () -> Unit,
) {
    val colors = Ds.colors
    val channel = DsChannelTint.of(show.channel)
    val heroGlow = DsColors.heroGlow(show.id.ifBlank { show.slug })
    val shape = RoundedCornerShape(DsRadius.Tile)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color = DsColors.HeroFill, shape = shape)
            // The site's `.catalog-hero`: `radial-gradient(ellipse at 82% 40%,
            // color-mix(in srgb, var(--hero-glow) 38%, transparent),
            // transparent 57%), #131923`. The stop is measured to the farthest
            // corner, so it is resolved against the drawn size.
            .drawBehind {
                val center = Offset(size.width * 0.82f, size.height * 0.40f)
                val corner = Offset(
                    x = if (center.x > size.width / 2f) 0f else size.width,
                    y = if (center.y > size.height / 2f) 0f else size.height,
                )
                val radius = (corner - center).getDistance() * 0.57f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(heroGlow.copy(alpha = 0.38f), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .padding(DsSpace.Xxl)
            .heightIn(min = 220.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DsSpace.Sm),
        ) {
            Text(
                text = show.title,
                style = MaterialTheme.typography.displayLarge,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DsSpace.Xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DsMetaChip(text = "${show.year}")
                DsMetaChip(
                    text = DsChannelTint.displayName(show.channel),
                    color = channel.accent,
                )
                DsMetaChip(text = show.ageRating.label)
                DsMetaChip(text = "${show.episodeCount} eps")
            }

            Text(
                text = show.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DsSpace.Md),
            ) {
                DsButton(
                    onClick = onWatch,
                    variant = DsButtonVariant.Primary,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Watch", style = MaterialTheme.typography.labelLarge)
                }
                DsButton(
                    onClick = onAddToList,
                    variant = DsButtonVariant.Glass,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("My List", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
