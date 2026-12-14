package com.deseneplay.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.testing.ProfileHarness
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.screens.CreateProfileScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The phone creation form on a real phone: an error must leave the button reachable. */
@RunWith(AndroidJUnit4::class)
class PhoneProfileDeviceTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var harness: ProfileHarness

    @Before
    fun setUp() {
        harness = ProfileHarness(ApplicationProvider.getApplicationContext())
        runBlocking { harness.repository.createProfile("Andrei", 0) }
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun anErrorKeepsTheCreateButtonOnScreen() {
        compose.setContent {
            DesenePlayTheme {
                CreateProfileScreen(harness.viewModel)
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("Andrei")
        compose.onNodeWithText("Creează profilul").performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Există deja un profil cu acest nume.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Există deja un profil cu acest nume.").assertIsDisplayed()

        val root = compose.onRoot().fetchSemanticsNode()
        val maxHeight = with(root.layoutInfo.density) { root.size.height.toDp().value }
        val button = compose.onNodeWithText("Creează profilul")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(
            "the create button is below the phone window: ${button.bottom.value} > $maxHeight dp",
            button.bottom.value <= maxHeight + 0.5f,
        )
    }
}
