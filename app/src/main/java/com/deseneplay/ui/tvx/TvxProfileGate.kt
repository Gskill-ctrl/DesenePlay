package com.deseneplay.ui.tvx

import androidx.compose.runtime.Composable
import com.deseneplay.ui.navigation.ProfileGateState
import com.deseneplay.ui.tvx.screens.TvxCreateProfileScreen
import com.deseneplay.ui.tvx.screens.TvxProfileGateLoading
import com.deseneplay.ui.tvx.screens.TvxProfilePickerScreen
import com.deseneplay.ui.viewmodel.ProfileViewModel

/** Picks the TV pre-app screen for the shared gate state. */
@Composable
internal fun TvxProfileGate(
    state: ProfileGateState,
    viewModel: ProfileViewModel,
) {
    when (state) {
        ProfileGateState.Loading -> TvxProfileGateLoading()
        ProfileGateState.CreateProfile -> TvxCreateProfileScreen(viewModel)
        ProfileGateState.ChooseProfile -> TvxProfilePickerScreen(viewModel)
        ProfileGateState.App -> Unit
    }
}
