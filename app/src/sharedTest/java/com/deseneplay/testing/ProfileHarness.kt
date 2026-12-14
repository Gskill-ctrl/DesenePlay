package com.deseneplay.testing

import android.content.Context
import androidx.room.Room
import com.deseneplay.data.local.DesenePlayDatabase
import com.deseneplay.data.local.prefs.SessionPrefs
import com.deseneplay.data.repository.ProfileRepository
import com.deseneplay.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.flow.MutableStateFlow

/** The narrow session seam, kept in memory for the runtime tests. */
class MemorySessionPrefs : SessionPrefs {
    override val activeProfileId = MutableStateFlow<String?>(null)
    var kidsMode: Boolean? = null

    override suspend fun setActiveProfileId(value: String?) {
        activeProfileId.value = value
    }

    override suspend fun setKidsMode(value: Boolean) {
        kidsMode = value
    }
}

/**
 * The real database, repository and ViewModel the app uses. Only the DataStore
 * session seam is replaced, so the screens write and read real Room rows.
 */
class ProfileHarness(context: Context) {
    val database: DesenePlayDatabase = Room.inMemoryDatabaseBuilder(
        context,
        DesenePlayDatabase::class.java,
    ).allowMainThreadQueries().build()

    val session = MemorySessionPrefs()
    val repository = ProfileRepository(database.profileDao(), session)
    val viewModel = ProfileViewModel(repository)

    fun close() {
        database.close()
    }
}
