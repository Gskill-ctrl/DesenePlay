package com.deseneplay.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.ui.tvx.TvMainActivity
import org.junit.AfterClass
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The TV shell end to end: the activity mounts the site composition exported
 * from the FigCraft file, and the header the design draws is the navigation.
 *
 * These launch the real activity rather than composing the frames, so they also
 * pin the scale: the authored 1920 x 1080 dp canvas has to fit the device's
 * 960 x 540 dp window, or the frame is cropped past its first section.
 */
@RunWith(AndroidJUnit4::class)
class TvxSiteShellTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<TvMainActivity>()

    companion object {
        @BeforeClass
        @JvmStatic
        fun seed() {
            TvSeed.prepare(withHistory = true)
        }

        @AfterClass
        @JvmStatic
        fun clean() {
            TvSeed.clean()
        }
    }

    private fun awaitText(text: String, timeoutMs: Long = 15_000) {
        composeRule.waitUntil(timeoutMs) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theSiteCompositionDrawsItsFirstSectionAndTicker() {
        awaitText("DIN LUMEA JETIX")
        // Past the fold only if the composition is scaled into the window rather
        // than cropped at 1:1: the second channel block and the ticker both sit
        // below y = 540 in the authored frame.
        awaitText("Cartoon Network")
        awaitText("ACUM ÎN EMISIE")
        // The rail of the A arm must not be mounted over the design's header.
        composeRule.onAllNodesWithText("Canalele copilăriei").assertCountEquals(0)
    }

    @Test
    fun theDesignsHeaderNavOpensTheCatalogue() {
        awaitText("DIN LUMEA JETIX")
        composeRule.onNodeWithTag("site-nav-Desene").performClick()
        awaitText("UN UNIVERS DE POVEȘTI")
        assertTrue(
            "the catalogue frame draws its own title",
            composeRule.onAllNodesWithText("UN UNIVERS DE POVEȘTI", substring = true)
                .fetchSemanticsNodes().isNotEmpty(),
        )
    }

    @Test
    fun theDesignsHeaderNavOpensTheProgramme() {
        awaitText("DIN LUMEA JETIX")
        composeRule.onNodeWithTag("site-nav-Program TV").performClick()
        awaitText("Programul TV DesenePlay")
    }
}
