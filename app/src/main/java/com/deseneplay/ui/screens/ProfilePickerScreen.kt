package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.domain.models.ProfileRules
import com.deseneplay.domain.models.ViewerProfile
import com.deseneplay.ui.components.PhoneCard
import com.deseneplay.ui.components.PhoneCta
import com.deseneplay.ui.components.PhoneCtaVariant
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.components.PhoneToggleRow
import com.deseneplay.ui.components.ProfileAvatar
import com.deseneplay.ui.components.ProfileAvatarPicker
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.components.DsTextField
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.viewmodel.ProfileViewModel

/**
 * "Cine se uită?": one tile per local profile, plus the inline new-profile form.
 *
 * A tap opens that profile and enters the app; the kids profile also turns on
 * kids mode. There is no account, so "Schimbă profilul" in Settings returns here
 * without a password.
 */
@Composable
fun ProfilePickerScreen(
    viewModel: ProfileViewModel,
    modifier: Modifier = Modifier,
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val profileError by viewModel.profileError.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newAvatar by remember { mutableStateOf(0) }
    var newKids by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PhoneMetrics.Gutter)
            .padding(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PhoneKicker("Profil")
        Text(
            text = "Cine se uită?",
            style = Ds.type.displayXl,
            color = Ds.colors.text,
        )
        Text(
            text = "Alege un profil. Toate profilurile rămân pe acest telefon.",
            style = Ds.type.bodySm,
            color = Ds.colors.muted,
        )

        session.profiles.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { profile ->
                    ProfileTile(
                        profile = profile,
                        onClick = { viewModel.selectProfile(profile.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (adding) {
            PhonePanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Profil nou", style = Ds.type.titleSm, color = Ds.colors.text)
                    DsTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = "Numele profilului",
                        placeholder = "Ex. Copii",
                    )
                    Text(
                        text = "ALEGE UN AVATAR",
                        style = Ds.type.eyebrow,
                        color = Ds.colors.muted,
                    )
                    ProfileAvatarPicker(
                        selected = newAvatar,
                        onSelect = { newAvatar = it },
                    )
                    PhoneToggleRow(
                        title = "Profil pentru copii",
                        subtitle = "Pornește modul copii la intrare",
                        checked = newKids,
                        onToggle = { newKids = !newKids },
                        accent = Ds.colors.gold,
                    )
                    if (profileError != null) {
                        Text(
                            text = profileError.orEmpty(),
                            style = Ds.type.meta,
                            color = Ds.colors.magenta,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhoneCta(
                            label = "Creează",
                            onClick = { viewModel.createProfile(newName, newAvatar, newKids) },
                            modifier = Modifier.weight(1f),
                            enabled = newName.isNotBlank(),
                        )
                        PhoneCta(
                            label = "Anulează",
                            onClick = {
                                adding = false
                                newName = ""
                                newAvatar = 0
                                newKids = false
                            },
                            modifier = Modifier.weight(1f),
                            variant = PhoneCtaVariant.Glass,
                        )
                    }
                }
            }
        } else if (session.profiles.size < ProfileRules.MaxProfiles) {
            PhoneCard(
                onClick = {
                    adding = true
                    newName = ""
                    newKids = false
                    newAvatar = (0 until ProfileRules.AvatarCount)
                        .firstOrNull { index -> session.profiles.none { it.avatarIndex == index } }
                        ?: 0
                },
                modifier = Modifier.fillMaxWidth(),
                background = Ds.colors.glass,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Ds.colors.glassStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.Plus,
                            contentDescription = null,
                            tint = Ds.colors.cyan,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = "Profil nou",
                        style = Ds.type.titleSm,
                        color = Ds.colors.text,
                    )
                }
            }
        }
    }
}

/** One profile: avatar, name and kids tag. */
@Composable
private fun ProfileTile(
    profile: ViewerProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PhoneCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProfileAvatar(avatarIndex = profile.avatarIndex, size = 56.dp)
            Text(
                text = profile.name,
                style = Ds.type.titleSm,
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (profile.kids) {
                Text(
                    text = "COPII",
                    style = Ds.type.tag,
                    color = Ds.colors.cyan,
                )
            }
        }
    }
}
