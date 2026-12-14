package com.deseneplay.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneCtaVariant
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.components.PhoneToggleRow
import com.deseneplay.ui.components.ProfileAvatar
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsColors
import com.deseneplay.ui.design.DsSeason
import com.deseneplay.ui.viewmodel.ProfileViewModel
import com.deseneplay.ui.viewmodel.SettingsViewModel
import kotlin.ranges.ClosedFloatingPointRange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings — the profile page on the site's language: one page head, then
 * kicker-led groups of pills, rows and sliders. Kids Mode keeps its optimistic
 * local mirror so the switch flips before the DataStore round-trip lands.
 */
@Composable
fun SettingsScreen(
    navController: androidx.navigation.NavHostController,
    viewModel: SettingsViewModel = hiltViewModel(),
    profileViewModel: ProfileViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val session by profileViewModel.session.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
    val lightweightGraphics by viewModel.lightweightGraphics.collectAsStateWithLifecycle()
    val readableFont by viewModel.readableFont.collectAsStateWithLifecycle()
    val parentalEnabled by viewModel.parentalEnabled.collectAsStateWithLifecycle()

    // ── Kids Mode: optimistic local state ────────────────────────────────────
    val kidsModeLocal = remember { MutableStateFlow(viewModel.kidsMode.value) }
    val kidsMode by kidsModeLocal.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.kidsMode.collect { kidsModeLocal.value = it }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PhoneMetrics.Gutter)
            .padding(top = 14.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // One "profil" per screen is enough: the page kicker used to say it,
        // the group kicker said it again and the card said it a third time.
        PhonePageIntro(
            title = "Setări",
            subtitle = "Tema, redarea și accesibilitatea, într-un singur loc.",
        )

        SettingGroup(kicker = "Profil") {
            ProfileCard(
                profileName = session.activeProfile?.name,
                avatarIndex = session.activeProfile?.avatarIndex ?: 0,
                onSwitchProfile = profileViewModel::switchProfile,
            )
        }

        SettingGroup(kicker = "Tema") {
            SeasonalThemeSelector(viewModel)
        }

        SettingGroup(kicker = "Redare") {
            PhoneToggleRow(
                title = "Mod copii",
                subtitle = "Doar conținut potrivit vârstei (3+ și 6+)",
                checked = kidsMode,
                onToggle = {
                    val next = !kidsMode
                    kidsModeLocal.value = next
                    viewModel.setKidsMode(next)
                },
                accent = Ds.colors.gold,
            )
            PhoneToggleRow(
                title = "Mișcare redusă",
                subtitle = "Oprește animațiile și tranzițiile",
                checked = reducedMotion,
                onToggle = { viewModel.setReducedMotion(!reducedMotion) },
            )
            PhoneToggleRow(
                title = "Grafică ușoară",
                subtitle = "Mai puțin GPU: fără umbre, glife și inele animate",
                checked = lightweightGraphics,
                onToggle = { viewModel.setLightweightGraphics(!lightweightGraphics) },
            )
            PhoneToggleRow(
                title = "Font lizibil",
                subtitle = "Font de sistem, pentru lizibilitate mai bună",
                checked = readableFont,
                onToggle = { viewModel.setReadableFont(!readableFont) },
            )
            PhoneToggleRow(
                title = "Control parental",
                subtitle = "PIN pentru conținutul pentru maturi",
                checked = parentalEnabled,
                onToggle = { viewModel.setParentalEnabled(!parentalEnabled) },
            )
            SettingSlider(
                label = "Volum",
                value = viewModel.playerVolume,
                onValueChange = { viewModel.setPlayerVolume(it) },
                valueRange = 0f..1f,
                format = { it.toInt().toString() },
                description = "Volumul redării",
            )
            SettingSlider(
                label = "Viteză de redare",
                value = viewModel.playerSpeed,
                onValueChange = { viewModel.setPlayerSpeed(it) },
                valueRange = 0.5f..2.0f,
                format = { formatSpeed(it) },
                description = "Viteza de redare",
            )
        }

        SettingGroup(kicker = "Despre") {
            PhonePanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "DesenePlay Android v1.0.0",
                        style = Ds.type.titleSm,
                        color = Ds.colors.text,
                    )
                    Text(
                        text = "Kotlin & Jetpack Compose",
                        style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                        color = Ds.colors.muted,
                    )
                    Text(
                        text = "Community project, not affiliated with DesenePlay. " +
                            "All content, artwork and streams are © deseneplay.com — " +
                            "catalog data is read from the site's public pages for in-app browsing " +
                            "with full attribution, per its published use signals. " +
                            "Please visit deseneplay.com to support the site.",
                        style = Ds.type.meta,
                        color = Ds.colors.muted,
                    )
                }
            }
        }
    }
}

/** The local profile: avatar, name and the one session action. */
@Composable
private fun ProfileCard(
    profileName: String?,
    avatarIndex: Int,
    onSwitchProfile: () -> Unit,
) {
    PhonePanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProfileAvatar(
                    avatarIndex = avatarIndex,
                    size = 44.dp,
                    contentDescription = profileName,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = profileName ?: "Profil",
                        style = Ds.type.titleSm,
                        color = Ds.colors.text,
                    )
                    Text(
                        text = "Salvat pe acest telefon",
                        style = Ds.type.meta,
                        color = Ds.colors.muted,
                    )
                }
            }
            PhoneCta(
                label = "Schimbă profilul",
                onClick = onSwitchProfile,
                modifier = Modifier.fillMaxWidth(),
                variant = PhoneCtaVariant.Glass,
            )
        }
    }
}

/** Kicker + the group's rows, with the page's spacing. */
@Composable
private fun SettingGroup(
    kicker: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PhoneKicker(kicker)
        content()
    }
}

@Composable
private fun SeasonalThemeSelector(viewModel: SettingsViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val persisted by viewModel.seasonalTheme.collectAsStateWithLifecycle()
    val selected = DsSeason.entries.firstOrNull { it.name == persisted } ?: DsSeason.Default
    val accent = seasonAccent(selected)

    Box {
        PhoneCard(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(PhoneMetrics.CardRadius),
            background = Ds.colors.surface,
            borderColor = Ds.colors.glassLine,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Temă sezonieră",
                        style = Ds.type.titleSm,
                        color = Ds.colors.text,
                    )
                    Text(
                        text = "Paleta sezonieră pentru tot app-ul",
                        style = Ds.type.meta,
                        color = Ds.colors.muted,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = selected.name.uppercase(),
                        style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                        color = accent,
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = "Alege tema",
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DsSeason.entries.forEach { theme ->
                val themeAccent = seasonAccent(theme)
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(themeAccent, RoundedCornerShape(6.dp)),
                            )
                            Text(
                                text = theme.name,
                                style = Ds.type.titleSm,
                                color = if (theme == selected) themeAccent else Ds.colors.text,
                            )
                        }
                    },
                    onClick = {
                        viewModel.setSeasonalTheme(theme.name)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Accent swatch for a season, from the palette so it cannot drift. */
private fun seasonAccent(theme: DsSeason): Color =
    if (theme == DsSeason.Default) DsColors.BroadcastAccent2 else theme.palette.amber

@Composable
private fun SettingSlider(
    label: String,
    value: StateFlow<Float>,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    description: String? = null,
) {
    val progress by value.collectAsStateWithLifecycle()
    PhonePanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = Ds.type.titleSm,
                    color = Ds.colors.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = format(progress),
                    style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                    color = Ds.colors.accent,
                )
            }
            Slider(
                value = progress,
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = Ds.colors.accent,
                    activeTrackColor = Ds.colors.accent,
                    inactiveTrackColor = Ds.colors.glassLine,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (description != null) {
                Text(
                    text = description,
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                )
            }
        }
    }
}

private fun formatSpeed(value: Float): String =
    if (value == value.toLong().toFloat()) "${value.toLong()}×" else String.format("%.1f×", value)
