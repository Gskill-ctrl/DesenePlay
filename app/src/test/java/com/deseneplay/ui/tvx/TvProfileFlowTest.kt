package com.deseneplay.ui.tvx

import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.deseneplay.testing.ProfileHarness
import com.deseneplay.ui.design.DesenePlayTvBroadcastTheme
import com.deseneplay.ui.navigation.ProfileGateState
import com.deseneplay.ui.navigation.TvDeepLinkGate
import com.deseneplay.ui.navigation.profileGateState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The real TV first-launch path at 960 x 540 dp: the gate state machine shows
 * the creation screen before the app content, and the production deep-link gate
 * stays closed until the profile is created and opened.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w960dp-h540dp")
class TvProfileFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var harness: ProfileHarness
    private var deepLinks = 0

    @Before
    fun setUp() {
        deepLinks = 0
        harness = ProfileHarness(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun `the creation gate comes first and deep links wait for a profile`() {
        compose.setContent {
            DesenePlayTvBroadcastTheme {
                val session by harness.viewModel.session.collectAsStateWithLifecycle()
                val gate = profileGateState(session)

                if (gate == ProfileGateState.App) {
                    Text("TV MAIN")
                } else {
                    TvxProfileGate(gate, harness.viewModel)
                }

                TvDeepLinkGate(session) {
                    LaunchedEffect(Unit) { deepLinks += 1 }
                }
            }
        }

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Creează profilul").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            assertEquals("deep link dispatched before a profile existed", 0, deepLinks)
            assertTrue(
                "TV app content mounted before a profile existed",
                compose.onAllNodesWithText("TV MAIN").fetchSemanticsNodes().isEmpty(),
            )
        }

        // The gate has no text input: a remote types on the app's own 10-foot
        // keyboard, so the test presses the same keys a viewer would.
        compose.runOnIdle {
            assertTrue(
                "the gate still offers a system text input",
                compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(),
            )
        }
        "ANDREI".forEach { letter ->
            compose.onNodeWithText(letter.toString()).performClick()
        }
        compose.runOnIdle {
            assertEquals("typing did not reach the TV form", "ANDREI", harness.viewModel.form.value.name)
        }
        compose.onNodeWithContentDescription("Avatar 3").performClick()
        compose.runOnIdle {
            assertEquals(
                "the avatar click did not reach the TV form",
                2,
                harness.viewModel.form.value.avatarIndex,
            )
        }
        compose.onNodeWithText("Creează profilul").assertIsDisplayed().performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("TV MAIN").fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { assertEquals(1, deepLinks) }

        val stored = runBlocking { harness.database.profileDao().profiles() }.single()
        assertEquals("ANDREI", stored.name)
        assertEquals(2, stored.avatarIndex)
        assertEquals(stored.id, harness.session.activeProfileId.value)
    }
}
