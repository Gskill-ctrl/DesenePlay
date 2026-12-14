package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.local.prefs.DataStorePrefs
import com.deseneplay.ui.design.DeviceCapability
import com.deseneplay.ui.tvx.player.ClarityPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Settings screen.
 *
 * Manages playback prefs and accessibility toggles persisted via DataStore.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: DataStorePrefs,
) : ViewModel() {

    val kidsMode: StateFlow<Boolean> = prefs.kidsMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val reducedMotion: StateFlow<Boolean> = prefs.reducedMotion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val readableFont: StateFlow<Boolean> = prefs.readableFont
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val parentalEnabled: StateFlow<Boolean> = prefs.parentalEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val playerVolume: StateFlow<Float> = prefs.playerVolume
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val playerSpeed: StateFlow<Float> = prefs.playerSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val seasonalTheme: StateFlow<String> = prefs.seasonalTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Default")

    /** TV clarity preset, falling back to the device-appropriate default. */
    val tvClarity: StateFlow<ClarityPreset> = prefs.tvClarity
        .map { ClarityPreset.fromKey(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ClarityPreset.defaultForCurrentDevice(),
        )

    /**
     * Heavy effects off. A stored value is the user's choice; "never chosen"
     * falls through to the device, because a budget stick cannot afford the
     * hero wash repainting a 1080p canvas thirty times a second while nobody
     * is touching anything.
     */
    val lightweightGraphics: StateFlow<Boolean> = prefs.lightweightGraphics
        .map { DeviceCapability.resolveLightweightGraphics(it, DeviceCapability.isBudgetDevice()) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DeviceCapability.defaultsToLightweightGraphics(),
        )

    fun setKidsMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setKidsMode(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefs.setReducedMotion(enabled) }
    }

    fun setReadableFont(enabled: Boolean) {
        viewModelScope.launch { prefs.setReadableFont(enabled) }
    }

    fun setParentalEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setParentalEnabled(enabled) }
    }

    fun setPlayerVolume(value: Float) {
        viewModelScope.launch { prefs.setPlayerVolume(value) }
    }

    fun setPlayerSpeed(speed: Float) {
        viewModelScope.launch { prefs.setPlayerSpeed(speed) }
    }

    fun setSeasonalTheme(theme: String) {
        viewModelScope.launch { prefs.setSeasonalTheme(theme) }
    }

    fun setTvClarity(preset: ClarityPreset) {
        viewModelScope.launch { prefs.setTvClarity(preset.key) }
    }

    fun setLightweightGraphics(enabled: Boolean) {
        viewModelScope.launch { prefs.setLightweightGraphics(enabled) }
    }
}
