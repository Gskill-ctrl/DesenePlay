package com.deseneplay.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deseneplay.data.repository.CreateProfileResult
import com.deseneplay.data.repository.ProfileError
import com.deseneplay.data.repository.ProfileRepository
import com.deseneplay.domain.models.ProfileRules
import com.deseneplay.domain.models.ViewerProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The profile creation form, the active profile and profile switching.
 *
 * [session] joins the stored active profile id with the database, so the shell
 * can pick one of three states: create the first profile, choose one, or the app.
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
) : ViewModel() {

    data class Form(
        val name: String = "",
        val avatarIndex: Int = 0,
        val error: String? = null,
        val busy: Boolean = false,
    )

    /**
     * @param loading true until the stored session has been read; the shell
     *   shows a plain page instead of flashing the creation form.
     */
    data class Session(
        val profiles: List<ViewerProfile> = emptyList(),
        val activeProfile: ViewerProfile? = null,
        val loading: Boolean = true,
    )

    private val _form = MutableStateFlow(Form())
    val form: StateFlow<Form> = _form

    private val _profileError = MutableStateFlow<String?>(null)
    val profileError: StateFlow<String?> = _profileError

    @OptIn(ExperimentalCoroutinesApi::class)
    val session: StateFlow<Session> = repository.activeProfileId
        .mapLatest { profileId ->
            val profiles = repository.profiles()
            Session(
                profiles = profiles,
                activeProfile = profiles.firstOrNull { it.id == profileId },
                loading = false,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Session())

    // ── Form ───────────────────────────────────────────────

    fun setName(value: String) {
        _form.value = _form.value.copy(name = value, error = null)
    }

    fun setAvatar(index: Int) {
        if (!ProfileRules.isAvatarValid(index)) return
        _form.value = _form.value.copy(avatarIndex = index, error = null)
    }

    /** Create the first profile from the welcome form and open it. */
    fun submit() {
        val form = _form.value
        if (form.busy) return
        _form.value = form.copy(busy = true, error = null)
        viewModelScope.launch {
            val error = createAndOpen(form.name, form.avatarIndex, kids = false)
            _form.value = if (error == null) {
                Form()
            } else {
                form.copy(busy = false, error = message(error))
            }
        }
    }

    // ── Profiles ───────────────────────────────────────────

    /** Open a profile and enter the app. */
    fun selectProfile(profileId: String) {
        viewModelScope.launch { repository.selectProfile(profileId) }
    }

    /** Add a profile to this device and open it. */
    fun createProfile(name: String, avatarIndex: Int, kids: Boolean) {
        _profileError.value = null
        viewModelScope.launch {
            val error = createAndOpen(name, avatarIndex, kids)
            if (error != null) _profileError.value = message(error)
        }
    }

    /** Back to the picker, keeping the profiles. */
    fun switchProfile() {
        viewModelScope.launch { repository.clearActiveProfile() }
    }

    /**
     * Create a profile and open it. Returns the rejection reason, or null on
     * success. A repository that throws must still release the button.
     */
    private suspend fun createAndOpen(
        name: String,
        avatarIndex: Int,
        kids: Boolean,
    ): ProfileError? {
        val result = try {
            repository.createProfile(name, avatarIndex, kids)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            return ProfileError.StorageFailure
        }
        return when (result) {
            is CreateProfileResult.Created -> {
                runCatching { repository.selectProfile(result.profile.id) }
                null
            }

            is CreateProfileResult.Rejected -> result.error
        }
    }

    private fun message(error: ProfileError): String = when (error) {
        ProfileError.EmptyName -> "Scrie un nume."
        ProfileError.InvalidAvatar -> "Alege un avatar."
        ProfileError.TooManyProfiles -> "Ai atins limita de ${ProfileRules.MaxProfiles} profiluri."
        ProfileError.DuplicateProfile -> "Există deja un profil cu acest nume."
        ProfileError.StorageFailure -> "Ceva nu a funcționat. Încearcă din nou."
    }
}
