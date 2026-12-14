package com.deseneplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.deseneplay.ui.debug.recomp
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.components.DsProgressTrack
import com.deseneplay.ui.icons.AppIcons

/**
 * The phone rendering of the two-canvas design language.
 *
 * The 10-foot shell (`ui/tvx/site`) draws one dark page: a mono kicker, a Bebas
 * display line, glass pills for metadata, pill CTAs, poster cards with a printed
 * age mark, and a pink "ACUM ÎN EMISIE" strip. This file is the same vocabulary
 * at thumb scale — full-bleed sections on [Ds.colors.background] instead of one
 * glass panel per block, the same rim lights and the same hierarchy — so the
 * phone reads as the small screen of one product, not as a second app.
 *
 * Nothing here is focus-driven: touch uses the default ripple, and the layout
 * metrics ([PhoneMetrics]) are phone-only values.
 */

object PhoneMetrics {
    /** Page gutter shared by every full-bleed block and shelf. */
    val Gutter: Dp = 20.dp

    /** Poster/row card radius: the 10-foot card radius, scaled. */
    val CardRadius: Dp = 14.dp

    /** Big panels (hero, channel world, schedule). */
    val PanelRadius: Dp = 20.dp

    /** Minimum touch target. */
    val MinTarget: Dp = 44.dp

    val CtaHeight: Dp = 50.dp
}

/** `.eyebrow` at phone size: uppercase JetBrains Mono, wide tracking, cyan. */
@Composable
fun PhoneKicker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ds.colors.cyan,
    maxLines: Int = 1,
) {
    Text(
        text = text.uppercase(),
        style = Ds.type.eyebrow,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Meta budget on a phone poster card: "2001 · CARTOON NETWORK" at 138 dp.
 *
 * The goal is that the channel — the token that separates two rows — is never
 * the part that gets cut.
 */
internal const val PhoneCardMetaChars: Int = 18

/** Ticker label budget on a phone: title and channel on one line. */
const val PhoneTickerChars: Int = 30

/** A page head: mono kicker, Bebas display title, muted sub-line. */
@Composable
fun PhonePageIntro(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    // Optional: a mono line above a heading is only worth its space when it
    // says something the heading does not.
    kicker: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            kicker?.let { PhoneKicker(it) }
            Text(
                text = title.uppercase(),
                style = Ds.type.displayMd,
                color = Ds.colors.text,
            )
            Text(
                text = subtitle,
                style = Ds.type.bodySm,
                color = Ds.colors.muted,
            )
        }
        trailing?.invoke()
    }
}

/** A shelf head: optional numbered tile, kicker, display title and a text link. */
@Composable
fun PhoneSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    number: String? = null,
    kicker: String? = null,
    accent: Color? = null,
    trailing: String? = null,
    onTrailing: (() -> Unit)? = null,
) {
    val tint = accent ?: Ds.colors.cyan
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (number != null) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .border(1.dp, tint, RoundedCornerShape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = number, style = Ds.type.eyebrow, color = tint)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (kicker != null) PhoneKicker(text = kicker, color = tint)
            Text(
                text = title,
                style = Ds.type.h2,
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            val action = onTrailing
            Text(
                text = if (action != null) "$trailing →" else trailing,
                style = Ds.type.meta,
                color = tint,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (action != null) Modifier.clickable(onClick = action) else Modifier,
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

/** Outlined metadata pill (`1995`, `85 episoade`, `JETIX`). */
@Composable
fun PhoneMetaPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = Ds.colors.text,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Ds.colors.glass)
            .border(1.dp, tint.copy(alpha = 0.45f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = Ds.type.meta, color = tint, maxLines = 1)
    }
}

enum class PhoneCtaVariant { Primary, Glass }

/**
 * Pill CTA. [PhoneCtaVariant.Primary] is the frames' pale periwinkle with ink
 * type; [PhoneCtaVariant.Glass] is the hairline glass pill.
 */
@Composable
fun PhoneCta(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    variant: PhoneCtaVariant = PhoneCtaVariant.Primary,
    enabled: Boolean = true,
) {
    val primary = variant == PhoneCtaVariant.Primary
    val shape = RoundedCornerShape(999.dp)
    val fill = if (primary) {
        Ds.colors.cta.copy(alpha = if (enabled) 1f else 0.4f)
    } else {
        Ds.colors.glass
    }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = PhoneMetrics.CtaHeight)
            .clip(shape)
            .background(fill)
            .border(
                width = 1.dp,
                color = if (primary) fill else Ds.colors.glassLine,
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = if (primary && enabled) Ds.colors.ink else Ds.colors.muted,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = Ds.type.button,
            color = when {
                !enabled -> Ds.colors.muted
                primary -> Ds.colors.ink
                else -> Ds.colors.text
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The one tappable surface: rounded clip, hairline rim, ripple on touch. */
@Composable
fun PhoneCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(PhoneMetrics.CardRadius),
    background: Color = Ds.colors.surface,
    borderColor: Color = Ds.colors.glassLine,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = PhoneMetrics.MinTarget, minHeight = PhoneMetrics.MinTarget)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        content = content,
    )
}

/** Poster art: fills its box, hairline rim, optional rotation for collages. */
@Composable
fun PhoneArtwork(
    imagePath: String,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(PhoneMetrics.CardRadius),
    rotation: Float = 0f,
) {
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .clip(shape)
            .background(Ds.colors.surfaceAlt)
            .border(1.dp, Ds.colors.glassLine, shape),
    ) {
        if (imagePath.isNotBlank()) {
            AsyncImage(
                model = imagePath,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * The site poster: 2:3 art, the age mark printed top-right, the title in two
 * lines and the `year · CHANNEL` line in mono underneath.
 */
@Composable
fun PhonePosterCard(
    show: Show,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kidsMode: Boolean = false,
) {
    recomp("PosterCard")
    val accent = DsChannelTint.of(show.channel).accent
    PhoneCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(PhoneMetrics.CardRadius),
        background = Color.Transparent,
        borderColor = Color.Transparent,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
            ) {
                PhoneArtwork(
                    imagePath = show.imagePath,
                    title = show.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = show.ageRating.label,
                        style = Ds.type.tag,
                        color = Ds.colors.green,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = show.title,
                style = Ds.type.titleSm,
                color = Ds.colors.text,
                minLines = 1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = "${show.year} · ${show.channel.displayLabel().uppercase()}"
                        .truncateAtWord(PhoneCardMetaChars),
                    style = Ds.type.eyebrow.copy(letterSpacing = 0.5.sp),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (kidsMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 2.dp,
                        color = Ds.colors.magenta.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(PhoneMetrics.CardRadius),
                    ),
            )
        }
    }
}

/**
 * A wide card for "continue watching": 16:9 art with its S/E mark, then the
 * show title, the episode name and the progress track.
 */
@Composable
fun PhoneWideCard(
    title: String,
    subtitle: String,
    imagePath: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    progress: Float? = null,
) {
    val topShape = RoundedCornerShape(
        topStart = PhoneMetrics.CardRadius,
        topEnd = PhoneMetrics.CardRadius,
    )
    PhoneCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(PhoneMetrics.CardRadius),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                PhoneArtwork(
                    imagePath = imagePath,
                    title = title,
                    modifier = Modifier.fillMaxSize(),
                    shape = topShape,
                )
                if (tag != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Ds.colors.background.copy(alpha = 0.82f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(text = tag, style = Ds.type.tag, color = Ds.colors.cyan)
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = Ds.type.titleSm,
                    color = Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (progress != null && progress > 0.01f) {
                    Spacer(Modifier.height(6.dp))
                    DsProgressTrack(fraction = progress)
                }
            }
        }
    }
}

/** Filter pill with an explicit selected fill and a check mark. */
@Composable
fun PhoneChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    val tint = accent ?: Ds.colors.accent
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.18f) else Ds.colors.glass)
            .border(1.dp, if (selected) tint else Ds.colors.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = label,
            style = Ds.type.titleSm,
            color = if (selected) tint else Ds.colors.text,
            maxLines = 1,
        )
    }
}

/** Settings row: title, sub-line and the site's pill switch. */
@Composable
fun PhoneToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    val tint = accent ?: Ds.colors.accent
    val shape = RoundedCornerShape(PhoneMetrics.CardRadius)
    PhoneCard(
        onClick = onToggle,
        // The switch is drawn, not a Material Switch, so nothing told a screen
        // reader which way it was set: the node reported `checkable=false`
        // whatever the stored value. State has to be declared, not painted.
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                stateDescription = if (checked) "Pornit" else "Oprit"
            },
        shape = shape,
        background = if (checked) tint.copy(alpha = 0.10f) else Ds.colors.surface,
        borderColor = if (checked) tint.copy(alpha = 0.55f) else Ds.colors.glassLine,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(text = title, style = Ds.type.titleSm, color = Ds.colors.text)
                Text(
                    text = subtitle,
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (checked) tint else Ds.colors.glass)
                    .border(
                        width = 1.dp,
                        color = if (checked) tint else Ds.colors.line,
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 4.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (checked) Ds.colors.ink else Ds.colors.muted),
                )
            }
        }
    }
}

/** A non-clickable card body: the same rim and fill, for panels of rows. */
@Composable
fun PhonePanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(PhoneMetrics.CardRadius),
    background: Color = Ds.colors.surface,
    borderColor: Color = Ds.colors.glassLine,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape),
        content = content,
    )
}

/** Hairline rule between page blocks. */
@Composable
fun PhoneHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Ds.colors.line),
    )
}

@Immutable
data class PhoneTickerItem(val label: String, val slug: String)

/**
 * "ACUM ÎN EMISIE": the pink live tag plus what is on air. The 10-foot strip
 * pins it under the content; on the phone it closes the billboard block, where
 * a thumb still reaches it. The phone shows one title, fitted to the strip, so
 * no label is ever cut by the pill edge — and the body composes once instead of
 * once per item, which is what the recomposition trace showed it for.
 */
@Composable
fun PhoneTicker(
    item: PhoneTickerItem?,
    onShow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    recomp("Ticker")
    if (item == null) return
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ds.colors.glass)
            .border(1.dp, Ds.colors.line, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(Ds.colors.pink)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = "● ACUM ÎN EMISIE",
                style = Ds.type.tag,
                color = Ds.colors.ink,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ds.colors.pink),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .clickable { onShow(item.slug) }
                .padding(horizontal = 2.dp, vertical = 2.dp),
        ) {
            Text(
                text = item.label,
                style = Ds.type.meta,
                color = Ds.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
