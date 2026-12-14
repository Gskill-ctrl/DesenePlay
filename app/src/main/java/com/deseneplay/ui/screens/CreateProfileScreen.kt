package com.deseneplay.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.ProfileAvatarPicker
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.components.DsButton
import com.deseneplay.ui.design.components.DsTextField
import com.deseneplay.ui.viewmodel.ProfileViewModel

/**
 * The welcome page the shell shows while this device has no profile.
 *
 * It asks for a name and an avatar only: there is no account, no email and no
 * password. The repository validates the name and the avatar, and a problem
 * comes back as a line under the picker.
 */
@Composable
fun CreateProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PhoneMetrics.Gutter)
            .padding(top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PhoneKicker("Profil")
        Text(
            text = "Bun venit",
            style = Ds.type.displayXl,
            color = Ds.colors.text,
        )
        Text(
            text = "Alege un nume și un avatar. Nu ai nevoie de email sau parolă.",
            style = Ds.type.bodySm,
            color = Ds.colors.muted,
        )

        DsTextField(
            value = form.name,
            onValueChange = viewModel::setName,
            label = "Numele tău",
            placeholder = "Ex. Andrei",
            imeAction = ImeAction.Done,
            onDone = viewModel::submit,
        )

        Text(
            text = "ALEGE UN AVATAR",
            style = Ds.type.eyebrow,
            color = Ds.colors.muted,
        )
        ProfileAvatarPicker(
            selected = form.avatarIndex,
            onSelect = viewModel::setAvatar,
        )

        Text(
            text = form.error ?: " ",
            style = Ds.type.meta,
            color = if (form.error != null) Ds.colors.magenta else Color.Transparent,
            modifier = Modifier.fillMaxWidth(),
        )

        // Enabled from the first frame. A disabled grey pill was the primary
        // action on the app's first screen, which read as "this app is broken"
        // rather than "type a name first". An empty name is caught on submit and
        // comes back as the line above, which is a message a viewer can act on.
        DsButton(
            onClick = viewModel::submit,
            enabled = !form.busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Creează profilul")
        }

        Text(
            text = "Profilul rămâne doar pe acest telefon.",
            style = Ds.type.meta,
            color = Ds.colors.muted,
        )
    }
}
