package com.deseneplay.data.local.prefs

import kotlinx.coroutines.flow.Flow

/**
 * The stored session: which local profile is active. There is no account and
 * no password, so this is the only session key.
 *
 * A narrow interface, so the profile repository is testable without a DataStore
 * file. [DataStorePrefs] is the real implementation.
 */
interface SessionPrefs {
    val activeProfileId: Flow<String?>

    suspend fun setActiveProfileId(value: String?)
    suspend fun setKidsMode(value: Boolean)
}
