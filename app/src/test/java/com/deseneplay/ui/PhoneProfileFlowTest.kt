package com.deseneplay.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.deseneplay.testing.ProfileHarness
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.navigation.PhoneProfileGate
import com.deseneplay.ui.screens.CreateProfileScreen
import com.deseneplay.ui.screens.ProfilePickerScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The real phone first-launch path: the gate, the Compose creation screen, the
 * ViewModel, the repository and an in-memory Room database. A profile is typed
 * and picked, then the gate must switch to the app content and Room must have
 * the row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp")
class PhoneProfileFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var harness: ProfileHarness

    @Before
    fun setUp() {
        harness = ProfileHarness(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun `first launch creates a profile and opens the app`() {
        compose.setContent {
            DesenePlayTheme {
                val session by harness.viewModel.session.collectAsStateWithLifecycle()
                PhoneProfileGate(
                    session = session,
                    topBar = {},
                    createProfile = { CreateProfileScreen(harness.viewModel) },
                    chooseProfile = { ProfilePickerScreen(harness.viewModel) },
                    content = { Text("ACASĂ") },
                )
            }
        }

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Bun venit").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            assertTrue(
                "main content was mounted before a profile existed",
                compose.onAllNodesWithText("ACASĂ").fetchSemanticsNodes().isEmpty(),
            )
        }

        compose.onNode(hasSetTextAction()).performTextInput("Andrei")
        compose.onNodeWithContentDescription("Avatar 2").performClick()
        compose.onNodeWithText("Creează profilul").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("ACASĂ").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("ACASĂ").assertIsDisplayed()

        val stored = runBlocking { harness.database.profileDao().profiles() }.single()
        assertEquals("Andrei", stored.name)
        assertEquals(1, stored.avatarIndex)
        assertFalse(stored.kids)
        assertEquals(stored.id, harness.session.activeProfileId.value)
        assertEquals(false, harness.session.kidsMode)
    }
}
