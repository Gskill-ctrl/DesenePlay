package com.deseneplay.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.viewmodel.ProfileViewModel

/** The three pre-app states plus the app, shared by the phone and TV shells. */
internal enum class ProfileGateState {
    Loading,
    CreateProfile,
    ChooseProfile,
    App,
}

/** The one gate decision the phone shell, TV shell and runtime tests use. */
internal fun profileGateState(session: ProfileViewModel.Session): ProfileGateState = when {
    session.loading -> ProfileGateState.Loading
    session.profiles.isEmpty() -> ProfileGateState.CreateProfile
    session.activeProfile == null -> ProfileGateState.ChooseProfile
    else -> ProfileGateState.App
}

/**
 * The phone session gate: creation page when there are no profiles, picker
 * when none is open, otherwise the app. The shell uses it, and the runtime
 * flow test mounts it with the real screens and ViewModel.
 */
@Composable
internal fun PhoneProfileGate(
    session: ProfileViewModel.Session,
    topBar: @Composable () -> Unit,
    createProfile: @Composable () -> Unit,
    chooseProfile: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    when (profileGateState(session)) {
        ProfileGateState.Loading -> SessionLoading()

        ProfileGateState.CreateProfile -> Column(modifier = Modifier.fillMaxSize()) {
            topBar()
            Box(modifier = Modifier.weight(1f)) { createProfile() }
        }

        ProfileGateState.ChooseProfile -> Column(modifier = Modifier.fillMaxSize()) {
            topBar()
            Box(modifier = Modifier.weight(1f)) { chooseProfile() }
        }

        ProfileGateState.App -> content()
    }
}

/**
 * Holds TV deep-link dispatch until a profile is open. The TV shell mounts the
 * nav host only after the creation gate, so navigating earlier has no graph.
 */
@Composable
internal fun TvDeepLinkGate(
    session: ProfileViewModel.Session,
    onReady: @Composable () -> Unit,
) {
    if (!session.loading && session.activeProfile != null) {
        onReady()
    }
}

/** Empty page while the stored session is read: one frame at most. */
@Composable
private fun SessionLoading() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Se încarcă…",
            style = Ds.type.bodySm,
            color = Ds.colors.muted,
        )
    }
}
