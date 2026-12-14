package com.deseneplay.ui.tvx

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.testing.ProfileHarness
import com.deseneplay.ui.design.DesenePlayTvBroadcastTheme
import com.deseneplay.ui.tvx.screens.TvxCreateProfileScreen
import com.deseneplay.ui.tvx.screens.TvxProfilePickerScreen
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The TV profile gate on a real TV device: the picker must hold the maximum of
 * six profiles inside the 960 x 540 dp canvas, and a rejected name must not push
 * the create button off the screen.
 */
@RunWith(AndroidJUnit4::class)
class TvProfileDeviceTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var harness: ProfileHarness

    private val names = listOf("Ana", "Bogdan", "Carla", "Dorin", "Elena", "Florin")

    @Before
    fun setUp() {
        harness = ProfileHarness(ApplicationProvider.getApplicationContext())
    }

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun sixProfilesFitOnScreenAndTheLastOneOpens() {
        runBlocking {
            names.forEachIndexed { index, name ->
                harness.repository.createProfile(name, index, kids = index == 2)
            }
        }
        compose.setContent {
            DesenePlayTvBroadcastTheme {
                TvxProfilePickerScreen(harness.viewModel)
            }
        }
        waitForText("Florin")

        val root = compose.onRoot().fetchSemanticsNode()
        val maxWidth = with(root.layoutInfo.density) { root.size.width.toDp().value }
        val maxHeight = with(root.layoutInfo.density) { root.size.height.toDp().value }

        names.forEach { name ->
            val bounds = compose.onNodeWithText(name)
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue(
                "$name overflows the picker width: ${bounds.left.value}..${bounds.right.value} dp",
                bounds.left.value >= -0.5f && bounds.right.value <= maxWidth + 0.5f,
            )
            assertTrue(
                "$name overflows the picker height: ${bounds.top.value}..${bounds.bottom.value} dp",
                bounds.top.value >= -0.5f && bounds.bottom.value <= maxHeight + 0.5f,
            )
        }

        compose.onNodeWithText("Florin").performClick()
        compose.waitUntil(10_000) { harness.session.activeProfileId.value != null }

        val stored = runBlocking { harness.database.profileDao().profiles() }
            .first { it.name == "Florin" }
        assertEquals(stored.id, harness.session.activeProfileId.value)
        assertEquals(false, harness.session.kidsMode)
    }

    @Test
    fun thePickerCreateButtonOpensTheForm() {
        runBlocking { harness.repository.createProfile("Ana", 0) }
        compose.setContent {
            DesenePlayTvBroadcastTheme {
                TvxProfilePickerScreen(harness.viewModel)
            }
        }
        waitForText("Profil nou")
        compose.onNodeWithText("Profil nou").assertIsDisplayed().performClick()
        waitForText("Creează profilul")
        compose.onNodeWithText("Creează profilul").assertIsDisplayed()
    }

    @Test
    fun anErrorKeepsTheCreateButtonOnScreen() {
        compose.setContent {
            DesenePlayTvBroadcastTheme {
                TvxCreateProfileScreen(harness.viewModel)
            }
        }
        waitForText("Creează profilul")
        compose.onNodeWithText("Creează profilul").assertIsDisplayed().performClick()
        waitForText("Scrie un nume.")

        val root = compose.onRoot().fetchSemanticsNode()
        val maxHeight = with(root.layoutInfo.density) { root.size.height.toDp().value }

        compose.onNodeWithText("Scrie un nume.").assertIsDisplayed()
        val button = compose.onNodeWithText("Creează profilul")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(
            "the create button is below the TV canvas: ${button.bottom.value} > $maxHeight dp",
            button.bottom.value <= maxHeight + 0.5f,
        )
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
