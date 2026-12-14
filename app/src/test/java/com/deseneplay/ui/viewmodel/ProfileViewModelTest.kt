package com.deseneplay.ui.viewmodel

import com.deseneplay.data.repository.CreateProfileResult
import com.deseneplay.data.repository.ProfileError
import com.deseneplay.data.repository.ProfileRepository
import com.deseneplay.domain.models.ViewerProfile
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The create button latches `busy` before it awaits the repository. Whatever
 * the repository does, the button has to come back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<ProfileRepository>()
    private val storedProfile = MutableStateFlow<String?>(null)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { repository.activeProfileId } returns storedProfile
        coEvery { repository.profiles() } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(): ProfileViewModel = ProfileViewModel(repository)

    @Test
    fun `a repository that throws still releases the create button`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.setName("Ana")
        coEvery { repository.createProfile(any(), any(), any()) } throws
            IllegalStateException("no such table")

        viewModel.submit()
        advanceUntilIdle()

        assertFalse("button stayed disabled", viewModel.form.value.busy)
        assertEquals(
            "Ceva nu a funcționat. Încearcă din nou.",
            viewModel.form.value.error,
        )
    }

    @Test
    fun `a rejected name is reported and the form stays usable`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.setName("Ana")
        coEvery { repository.createProfile(any(), any(), any()) } returns
            CreateProfileResult.Rejected(ProfileError.DuplicateProfile)

        viewModel.submit()
        advanceUntilIdle()

        assertFalse(viewModel.form.value.busy)
        assertEquals(
            "Există deja un profil cu acest nume.",
            viewModel.form.value.error,
        )
        assertEquals("Ana", viewModel.form.value.name)
    }

    @Test
    fun `a created profile is opened and the form clears`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.setName("Ana")
        viewModel.setAvatar(3)
        val profile = ViewerProfile(id = "p1", name = "Ana", avatarIndex = 3, kids = false)
        coEvery { repository.createProfile(any(), any(), any()) } returns
            CreateProfileResult.Created(profile)
        coEvery { repository.selectProfile("p1") } returns true

        viewModel.submit()
        advanceUntilIdle()

        assertEquals("", viewModel.form.value.name)
        assertEquals(0, viewModel.form.value.avatarIndex)
        assertFalse(viewModel.form.value.busy)
        assertNull(viewModel.form.value.error)
        coVerify { repository.selectProfile("p1") }
    }

    @Test
    fun `adding a profile from the picker opens it`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val profile = ViewerProfile(id = "p2", name = "Copii", avatarIndex = 1, kids = true)
        coEvery { repository.createProfile(any(), any(), any()) } returns
            CreateProfileResult.Created(profile)
        coEvery { repository.selectProfile("p2") } returns true

        viewModel.createProfile("Copii", 1, kids = true)
        advanceUntilIdle()

        assertNull(viewModel.profileError.value)
        coVerify { repository.selectProfile("p2") }
    }

    @Test
    fun `a rejected new profile shows the picker error`() = runTest(dispatcher) {
        val viewModel = viewModel()
        coEvery { repository.createProfile(any(), any(), any()) } returns
            CreateProfileResult.Rejected(ProfileError.TooManyProfiles)

        viewModel.createProfile("Nou", 0, kids = false)
        advanceUntilIdle()

        assertEquals(
            "Ai atins limita de 6 profiluri.",
            viewModel.profileError.value,
        )
    }

    @Test
    fun `switching profile clears the active id`() = runTest(dispatcher) {
        val viewModel = viewModel()
        coEvery { repository.clearActiveProfile() } returns Unit

        viewModel.switchProfile()
        advanceUntilIdle()

        coVerify { repository.clearActiveProfile() }
    }

    @Test
    fun `an unknown avatar is ignored`() {
        val viewModel = viewModel()
        viewModel.setAvatar(2)
        viewModel.setAvatar(99)

        assertEquals(2, viewModel.form.value.avatarIndex)
        assertTrue(viewModel.form.value.avatarIndex in 0..5)
    }
}
