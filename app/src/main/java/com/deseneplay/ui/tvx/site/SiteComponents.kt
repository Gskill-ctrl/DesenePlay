package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deseneplay.domain.models.Episode
import com.deseneplay.domain.models.Show
import com.deseneplay.ui.components.displayLabel
import com.deseneplay.ui.components.truncateAtWord
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons

/**
 * Shared building blocks for the TV surfaces that have no Figma frame of their
 * own (Search, My List, Collections, Profile).
 *
 * They intentionally reuse [SiteHeader], [SiteCard], [SiteButton] and the site
 * type ramp, so those routes live on the same 1920 x 1080 canvas and focus
 * language as the five exported frames.
 */

@Composable
internal fun SitePageIntro(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    kicker: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // The kicker is optional on purpose: a mono line above a heading is
            // only worth its space when it says something the heading does not.
            kicker?.let {
                Text(
                    text = it,
                    style = siteMono(11, tracking = 2f),
                    color = Ds.colors.cyan,
                )
            }
            Text(
                text = title,
                style = siteDisplay(54, tracking = 1f),
                color = Ds.colors.text,
            )
            Text(
                text = subtitle,
                style = siteBody(15, 22),
                color = Ds.colors.muted,
            )
        }
        trailing()
    }
}

@Composable
internal fun SiteSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = siteDisplay(28),
            color = Ds.colors.text,
        )
        Spacer(Modifier.weight(1f))
        trailing?.let {
            Text(
                text = it,
                style = siteMono(10, tracking = 1.2f),
                color = Ds.colors.muted,
            )
        }
    }
}

/** A centered loading/empty/error panel with at least one focused real route. */
@Composable
internal fun SiteStatePanel(
    title: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryFocus: FocusRequester? = null,
    kicker: String? = null,
    message: String? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.width(860.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            kicker?.let {
                Text(
                    text = it,
                    style = siteMono(12, tracking = 1.8f),
                    color = Ds.colors.gold,
                )
            }
            Text(
                text = title,
                style = siteDisplay(40),
                color = Ds.colors.text,
            )
            // No message by default: an empty state that states its condition
            // and offers the next action does not also need a sentence telling
            // the viewer how the app works.
            message?.let {
                Text(
                    text = it,
                    style = siteBody(15, 22),
                    color = Ds.colors.muted,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SiteButton(
                    label = primaryLabel,
                    onClick = onPrimary,
                    focusRequester = primaryFocus,
                )
                if (secondaryLabel != null && onSecondary != null) {
                    SiteButton(
                        label = secondaryLabel,
                        onClick = onSecondary,
                        variant = SiteButtonVariant.Secondary,
                    )
                }
            }
        }
    }
}

/** Poster used by Search, My List and Collections. */
@Composable
internal fun SiteScreenPoster(
    show: Show,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        background = Color.Transparent,
        borderColor = Color.Transparent,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(Ds.colors.surfaceAlt, RoundedCornerShape(14.dp)),
            ) {
                SiteArtwork(
                    showTitle = show.title,
                    imagePath = show.imagePath,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(14.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.78f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = show.ageRating.label,
                        style = siteMono(10, tracking = 0.4f),
                        color = Ds.colors.green,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = show.title,
                style = siteBody(17, 22, FontWeight.Bold),
                color = Ds.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${show.year} · ${show.channel.displayLabel().uppercase()}"
                    .truncateAtWord(CardMetaChars),
                style = siteMono(10, tracking = 0.5f),
                color = Ds.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One continue-watching card: artwork, episode label and its show title. */
@Composable
internal fun SiteContinueCard(
    title: String,
    episode: Episode,
    imagePath: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        background = Ds.colors.surface,
        borderColor = Ds.colors.glassLine,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                SiteArtwork(
                    showTitle = title,
                    imagePath = imagePath,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Ds.colors.background.copy(alpha = 0.82f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "S${episode.season} E${episode.number}",
                        style = siteMono(10, tracking = 0.4f),
                        color = Ds.colors.cyan,
                    )
                }
            }
            Column(modifier = Modifier.padding(13.dp)) {
                Text(
                    text = title,
                    style = siteBody(16, 21, FontWeight.Bold),
                    color = Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = episode.name,
                    style = siteBody(12, 17),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A settings row with a real selected treatment and a focus ring. */
@Composable
internal fun SiteToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    accent: Color,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onToggle,
        // The switch is painted here, not a Material Switch, so its state has
        // to be declared: without it a screen reader hears the same thing
        // whether "Mod pentru copii" is on or off, and these are the parental
        // controls.
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                stateDescription = if (checked) "Pornit" else "Oprit"
            },
        shape = RoundedCornerShape(14.dp),
        background = if (checked) accent.copy(alpha = 0.12f) else Ds.colors.surface,
        borderColor = if (checked) accent.copy(alpha = 0.6f) else Ds.colors.glassLine,
        focusColor = Ds.colors.focus,
        focusRequester = focusRequester,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = siteBody(17, 22, FontWeight.Bold),
                    color = Ds.colors.text,
                )
                Text(
                    text = subtitle,
                    style = siteBody(12, 17),
                    color = Ds.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (checked) accent else Ds.colors.glass)
                    .border(1.dp, if (checked) accent else Ds.colors.line, RoundedCornerShape(999.dp))
                    .padding(horizontal = 5.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (checked) Ds.colors.ink else Ds.colors.muted),
                )
            }
        }
    }
}

/** A filter/clarity pill with an explicit selected fill. */
@Composable
internal fun SiteChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    SiteCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        background = if (selected) accent.copy(alpha = 0.18f) else Ds.colors.glass,
        borderColor = if (selected) accent else Ds.colors.line,
        focusColor = Ds.colors.focus,
        focusedScale = 1.03f,
        focusRequester = focusRequester,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = siteBody(14, 18, FontWeight.Bold),
                color = if (selected) accent else Ds.colors.text,
                maxLines = 1,
            )
        }
    }
}
