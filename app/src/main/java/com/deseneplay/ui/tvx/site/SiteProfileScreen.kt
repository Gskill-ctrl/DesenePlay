package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deseneplay.ui.components.ProfileAvatar
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.navigation.Screen
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.player.ClarityPreset
import com.deseneplay.ui.viewmodel.ProfileViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel

/**
 * TV Profil — no Figma frame; the settings surface uses the site header and
 * canvas. Every preference has a visible checked state, a focus ring, and a
 * real effect; the catalog button is the explicit way off the page.
 */
@Composable
fun SiteProfileScreen(
    navController: NavHostController,
    viewModel: SettingsViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
) {
    val session by profileViewModel.session.collectAsStateWithLifecycle()
    val activeProfile = session.activeProfile
    val kidsMode by viewModel.kidsMode.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
    val readableFont by viewModel.readableFont.collectAsStateWithLifecycle()
    val tvClarity by viewModel.tvClarity.collectAsStateWithLifecycle()
    val lightweightGraphics by viewModel.lightweightGraphics.collectAsStateWithLifecycle()

    val profile = SiteProfileViewState(
        kidsMode = kidsMode,
        reducedMotion = reducedMotion,
        readableFont = readableFont,
        clarity = tvClarity,
        lightweightGraphics = lightweightGraphics,
    )

    val firstPref = remember { FocusRequester() }
    TvxEntryFocus(firstPref, key = "site-profile-entry")

    Column(modifier = Modifier.fillMaxSize()) {
        SiteHeader(navController)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 38.dp),
        ) {
            // The kicker repeated the heading word for word; the subtitle
            // already carries the "local" idea.
            SitePageIntro(
                title = "PROFIL",
                subtitle = "Setările televizorului, păstrate local pentru următoarea sesiune.",
            )
            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Column(modifier = Modifier.width(520.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Ds.colors.surface)
                            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(18.dp))
                            .padding(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileAvatar(
                            avatarIndex = activeProfile?.avatarIndex ?: 0,
                            size = 72.dp,
                            contentDescription = activeProfile?.name,
                        )
                        Spacer(Modifier.width(18.dp))
                        Column {
                            Text(
                                text = activeProfile?.name ?: "Vizitator",
                                style = siteBody(26, 32, androidx.compose.ui.text.font.FontWeight.Bold),
                                color = Ds.colors.text,
                            )
                            Text(
                                text = "Profil local · setări salvate pe televizor",
                                style = siteBody(13, 19),
                                color = Ds.colors.muted,
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Ds.colors.surface)
                            .border(1.dp, Ds.colors.glassLine, RoundedCornerShape(18.dp))
                            .padding(24.dp),
                    ) {
                        Text(
                            text = "DESPRE APLICAȚIE",
                            style = siteMono(10, tracking = 1.8f),
                            color = Ds.colors.cyan,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "DesenePlay TV aduce catalogul deseneplay.com pe televizor, " +
                                "cu catalog offline după prima descărcare.",
                            style = siteBody(15, 23),
                            color = Ds.colors.muted,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SiteButton(
                            label = "Vezi catalogul",
                            onClick = { navController.navigateSiteRoute(profile.catalogRoute) },
                            variant = SiteButtonVariant.Secondary,
                        )
                        SiteButton(
                            label = "Schimbă profilul",
                            onClick = { profileViewModel.switchProfile() },
                            variant = SiteButtonVariant.Secondary,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SiteSectionHeading(title = "PREFERINȚE")
                    Spacer(Modifier.height(2.dp))
                    profile.toggles.forEach { toggle ->
                        SiteToggleRow(
                            title = toggle.title,
                            subtitle = toggle.subtitle,
                            checked = toggle.checked,
                            onToggle = {
                                val next = profile.toggled(toggle.toggle)
                                when (toggle.toggle) {
                                    SiteProfileToggle.KidsMode -> viewModel.setKidsMode(next.kidsMode)
                                    SiteProfileToggle.ReducedMotion ->
                                        viewModel.setReducedMotion(next.reducedMotion)
                                    SiteProfileToggle.ReadableFont ->
                                        viewModel.setReadableFont(next.readableFont)

                                    SiteProfileToggle.LightweightGraphics ->
                                        viewModel.setLightweightGraphics(next.lightweightGraphics)
                                }
                            },
                            accent = when (toggle.toggle) {
                                SiteProfileToggle.KidsMode -> Ds.colors.cyan
                                SiteProfileToggle.ReducedMotion -> Ds.colors.gold
                                SiteProfileToggle.ReadableFont -> Ds.colors.pink
                                SiteProfileToggle.LightweightGraphics -> Ds.colors.accent
                            },
                            focusRequester = if (toggle.toggle == profile.entryToggle) {
                                firstPref
                            } else {
                                null
                            },
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "CLARITATE IMAGINE",
                        style = siteMono(10, tracking = 1.6f),
                        color = Ds.colors.muted,
                    )
                    Text(
                        text = profile.clarity.subtitle,
                        style = siteBody(12, 18),
                        color = Ds.colors.muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile.clarityChoices.forEach { choice ->
                            SiteChoiceChip(
                                label = choice.label,
                                selected = choice.selected,
                                onClick = { viewModel.setTvClarity(choice.preset) },
                                accent = Ds.colors.gold,
                            )
                        }
                    }
                }
            }
        }
    }
}
