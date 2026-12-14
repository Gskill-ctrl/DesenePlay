package com.deseneplay.data.repository

import com.deseneplay.data.local.dao.ProfileDao
import com.deseneplay.data.local.entities.ProfileEntity
import com.deseneplay.data.local.prefs.SessionPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ProfileRepositoryTest {

    private class FakeProfileDao : ProfileDao {
        val rows = linkedMapOf<String, ProfileEntity>()
        var failNextInsert = false

        override suspend fun profiles(): List<ProfileEntity> =
            rows.values.sortedBy { it.createdAt }

        override suspend fun findProfile(id: String): ProfileEntity? = rows[id]

        override suspend fun insertProfile(profile: ProfileEntity) {
            if (failNextInsert) {
                failNextInsert = false
                throw IllegalStateException("disk full")
            }
            check(!rows.containsKey(profile.id)) { "duplicate id" }
            rows[profile.id] = profile
        }
    }

    private class FakeSession : SessionPrefs {
        override val activeProfileId = MutableStateFlow<String?>(null)
        var kidsMode: Boolean? = null

        override suspend fun setActiveProfileId(value: String?) {
            activeProfileId.value = value
        }

        override suspend fun setKidsMode(value: Boolean) {
            kidsMode = value
        }
    }

    private lateinit var dao: FakeProfileDao
    private lateinit var session: FakeSession
    private lateinit var repository: ProfileRepository

    @Before
    fun setup() {
        dao = FakeProfileDao()
        session = FakeSession()
        repository = ProfileRepository(dao, session)
    }

    @Test
    fun `creating a profile needs only a name and an avatar`() = runTest {
        val result = repository.createProfile("  Ana  ", 2) as CreateProfileResult.Created

        assertEquals("Ana", result.profile.name)
        assertEquals(2, result.profile.avatarIndex)
        assertFalse(result.profile.kids)

        val stored = dao.rows.values.single()
        assertEquals("Ana", stored.name)
        assertEquals(2, stored.avatarIndex)
        assertFalse(stored.kids)
    }

    @Test
    fun `a blank or long name and an unknown avatar are rejected`() = runTest {
        assertEquals(
            ProfileError.EmptyName,
            (repository.createProfile("   ", 0) as CreateProfileResult.Rejected).error,
        )
        assertEquals(
            ProfileError.EmptyName,
            (repository.createProfile("x".repeat(25), 0) as CreateProfileResult.Rejected).error,
        )
        assertEquals(
            ProfileError.InvalidAvatar,
            (repository.createProfile("Ana", ProfileRulesAvatarOutsideRange) as CreateProfileResult.Rejected).error,
        )
        assertEquals(0, dao.rows.size)
    }

    @Test
    fun `duplicate names are rejected ignoring case and spacing`() = runTest {
        repository.createProfile("Ana", 0)

        val again = repository.createProfile("  ana  ", 1)

        assertEquals(ProfileError.DuplicateProfile, (again as CreateProfileResult.Rejected).error)
        assertEquals(1, dao.rows.size)
    }

    @Test
    fun `a device stops at six profiles`() = runTest {
        (1..6).forEach { index ->
            assertEquals(
                CreateProfileResult.Created::class,
                repository.createProfile("Profil $index", index - 1)::class,
            )
        }

        val seventh = repository.createProfile("Profil 7", 0)

        assertEquals(ProfileError.TooManyProfiles, (seventh as CreateProfileResult.Rejected).error)
        assertEquals(6, dao.rows.size)
    }

    @Test
    fun `a storage failure is reported instead of crashing`() = runTest {
        dao.failNextInsert = true

        val result = repository.createProfile("Ana", 0)

        assertEquals(ProfileError.StorageFailure, (result as CreateProfileResult.Rejected).error)
        assertNull(session.activeProfileId.value)
    }

    @Test
    fun `selecting a profile opens it and sets the kids default`() = runTest {
        val kids = repository.createProfile("Copii", 3, kids = true) as CreateProfileResult.Created
        val adult = repository.createProfile("Ana", 0) as CreateProfileResult.Created

        assertTrue(repository.selectProfile(kids.profile.id))
        assertEquals(kids.profile.id, session.activeProfileId.value)
        assertEquals(true, session.kidsMode)

        assertTrue(repository.selectProfile(adult.profile.id))
        assertEquals(adult.profile.id, session.activeProfileId.value)
        assertEquals(false, session.kidsMode)
    }

    @Test
    fun `selecting an unknown profile changes nothing`() = runTest {
        val opened = repository.selectProfile("missing")

        assertFalse(opened)
        assertNull(session.activeProfileId.value)
        assertNull(session.kidsMode)
    }

    @Test
    fun `switching back to the picker keeps every profile`() = runTest {
        val created = repository.createProfile("Ana", 0) as CreateProfileResult.Created
        repository.selectProfile(created.profile.id)

        repository.clearActiveProfile()

        assertNull(session.activeProfileId.value)
        assertEquals(1, repository.profiles().size)
    }

    private companion object {
        const val ProfileRulesAvatarOutsideRange = 99
    }
}
