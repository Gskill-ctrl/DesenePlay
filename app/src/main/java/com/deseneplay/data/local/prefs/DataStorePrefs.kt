package com.deseneplay.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by
    preferencesDataStore(name = "deseneplay_prefs")

@Singleton
class DataStorePrefs(
    private val context: Context,
) : SessionPrefs {
    private val dataStore: DataStore<Preferences> = context.dataStore

    // ── Preferences keys ────────────────────────────────────

    companion object {
        val KIDS_MODE = booleanPreferencesKey("kids_mode")
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val READABLE_FONT = booleanPreferencesKey("readable_font")
        val PLAYER_VOLUME = floatPreferencesKey("player_volume")
        val PLAYER_MUTED = booleanPreferencesKey("player_muted")
        val PLAYER_SPEED = floatPreferencesKey("player_speed")
        val SELECTED_CHANNEL = stringPreferencesKey("selected_channel")
        val SELECTED_AGE_RATING = stringPreferencesKey("selected_age_rating")
        val SELECTED_SORT = stringPreferencesKey("selected_sort")
        val LAST_CATALOG_REFRESH = longPreferencesKey("last_catalog_refresh")
        val SEASONAL_THEME = stringPreferencesKey("seasonal_theme")
        val TV_CLARITY = stringPreferencesKey("tv_clarity")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        // Skips per-frame gradients, blur filters, and animated glow rings on
        // low-end TV sticks (1–2 GB RAM). Keeps the UI fully functional.
        val LIGHTWEIGHT_GRAPHICS = booleanPreferencesKey("lightweight_graphics")
    }

    // ── Typed accessors ────────────────────────────────────

    val kidsMode: Flow<Boolean> =
        dataStore.data.map { it[KIDS_MODE] ?: false }

    val parentalEnabled: Flow<Boolean> =
        dataStore.data.map { it[PARENTAL_ENABLED] ?: false }

    val reducedMotion: Flow<Boolean> =
        dataStore.data.map { it[REDUCED_MOTION] ?: false }

    val readableFont: Flow<Boolean> =
        dataStore.data.map { it[READABLE_FONT] ?: false }

    val playerVolume: Flow<Float> =
        dataStore.data.map { it[PLAYER_VOLUME] ?: 1.0f }

    val playerMuted: Flow<Boolean> =
        dataStore.data.map { it[PLAYER_MUTED] ?: false }

    val playerSpeed: Flow<Float> =
        dataStore.data.map { it[PLAYER_SPEED] ?: 1.0f }

    val selectedChannel: Flow<String?> =
        dataStore.data.map { it[SELECTED_CHANNEL] }

    val selectedAgeRating: Flow<String?> =
        dataStore.data.map { it[SELECTED_AGE_RATING] }

    val selectedSort: Flow<String> =
        dataStore.data.map { it[SELECTED_SORT] ?: "alpha" }

    val lastCatalogRefresh: Flow<Long> =
        dataStore.data.map { it[LAST_CATALOG_REFRESH] ?: 0L }

    val seasonalTheme: Flow<String> =
        dataStore.data.map { it[SEASONAL_THEME] ?: "Default" }

    /** TV player clarity preset key; null until the user picks one. */
    val tvClarity: Flow<String?> =
        dataStore.data.map { it[TV_CLARITY] }

    /** Lightweight-graphics preference; null until the user picks one. */
    val lightweightGraphics: Flow<Boolean?> =
        dataStore.data.map { it[LIGHTWEIGHT_GRAPHICS] }

    /** Active local profile, null while the picker is open. */
    override val activeProfileId: Flow<String?> =
        dataStore.data.map { it[ACTIVE_PROFILE_ID] }

    // ── Setters ────────────────────────────────────────────

    override suspend fun setKidsMode(value: Boolean) {
        dataStore.edit { it[KIDS_MODE] = value }
    }

    suspend fun setParentalEnabled(value: Boolean) =
        dataStore.edit { it[PARENTAL_ENABLED] = value }

    suspend fun setReducedMotion(value: Boolean) =
        dataStore.edit { it[REDUCED_MOTION] = value }

    suspend fun setReadableFont(value: Boolean) =
        dataStore.edit { it[READABLE_FONT] = value }

    suspend fun setPlayerVolume(value: Float) =
        dataStore.edit { it[PLAYER_VOLUME] = value }

    suspend fun setPlayerMuted(value: Boolean) =
        dataStore.edit { it[PLAYER_MUTED] = value }

    suspend fun setPlayerSpeed(value: Float) =
        dataStore.edit { it[PLAYER_SPEED] = value }

    suspend fun setSelectedChannel(value: String?) =
        dataStore.edit {
            if (value == null) it.remove(SELECTED_CHANNEL)
            else it[SELECTED_CHANNEL] = value
        }

    suspend fun setSelectedAgeRating(value: String?) =
        dataStore.edit {
            if (value == null) it.remove(SELECTED_AGE_RATING)
            else it[SELECTED_AGE_RATING] = value
        }

    suspend fun setSelectedSort(value: String) =
        dataStore.edit { it[SELECTED_SORT] = value }

    suspend fun setLastCatalogRefresh(value: Long) =
        dataStore.edit { it[LAST_CATALOG_REFRESH] = value }

    suspend fun setSeasonalTheme(value: String) =
        dataStore.edit { it[SEASONAL_THEME] = value }

    suspend fun setTvClarity(value: String) =
        dataStore.edit { it[TV_CLARITY] = value }

    suspend fun setLightweightGraphics(value: Boolean) =
        dataStore.edit { it[LIGHTWEIGHT_GRAPHICS] = value }

    override suspend fun setActiveProfileId(value: String?) {
        dataStore.edit {
            if (value == null) it.remove(ACTIVE_PROFILE_ID)
            else it[ACTIVE_PROFILE_ID] = value
        }
    }
}