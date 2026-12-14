package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.ProfileDao
import com.deseneplay.data.local.entities.ProfileEntity
import com.deseneplay.data.local.prefs.SessionPrefs
import com.deseneplay.data.local.toDomain
import com.deseneplay.domain.models.ProfileRules
import com.deseneplay.domain.models.ViewerProfile
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Why creating a profile did not go through. */
enum class ProfileError {
    EmptyName,
    InvalidAvatar,
    TooManyProfiles,
    DuplicateProfile,
    StorageFailure,
}

sealed interface CreateProfileResult {
    data class Created(val profile: ViewerProfile) : CreateProfileResult
    data class Rejected(val error: ProfileError) : CreateProfileResult
}

/**
 * The device profiles: create one with a name and an avatar, then open it.
 *
 * Nothing leaves the device. There is no account, no email and no password;
 * the session is one DataStore key holding the active profile id.
 */
@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val session: SessionPrefs,
) {

    val activeProfileId: Flow<String?> get() = session.activeProfileId

    /** Every profile on this device, oldest first. */
    suspend fun profiles(): List<ViewerProfile> =
        runCatching { profileDao.profiles() }
            .getOrDefault(emptyList())
            .map { it.toDomain() }

    /** Store a new profile. The first profile needs no account behind it. */
    suspend fun createProfile(
        name: String,
        avatarIndex: Int,
        kids: Boolean = false,
    ): CreateProfileResult {
        val cleanName = name.trim()
        if (!ProfileRules.isNameValid(cleanName)) {
            return CreateProfileResult.Rejected(ProfileError.EmptyName)
        }
        if (!ProfileRules.isAvatarValid(avatarIndex)) {
            return CreateProfileResult.Rejected(ProfileError.InvalidAvatar)
        }

        val existing = profiles()
        if (existing.size >= ProfileRules.MaxProfiles) {
            return CreateProfileResult.Rejected(ProfileError.TooManyProfiles)
        }
        if (existing.any { it.name.equals(cleanName, ignoreCase = true) }) {
            return CreateProfileResult.Rejected(ProfileError.DuplicateProfile)
        }

        val profile = ProfileEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            avatarIndex = avatarIndex,
            kids = kids,
            createdAt = System.currentTimeMillis(),
        )
        val stored = runCatching { profileDao.insertProfile(profile) }
        if (stored.isFailure) {
            return CreateProfileResult.Rejected(ProfileError.StorageFailure)
        }
        return CreateProfileResult.Created(profile.toDomain())
    }

    /** Open a profile: it becomes the active one and sets the kids-mode default. */
    suspend fun selectProfile(profileId: String): Boolean {
        val profile = runCatching { profileDao.findProfile(profileId) }.getOrNull() ?: return false
        session.setActiveProfileId(profile.id)
        session.setKidsMode(profile.kids)
        return true
    }

    /** Close the active profile without removing it: shows the profile picker. */
    suspend fun clearActiveProfile() = session.setActiveProfileId(null)
}
