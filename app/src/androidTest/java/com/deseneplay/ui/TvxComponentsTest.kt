package com.deseneplay.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DesenePlayTvTheme
import com.deseneplay.ui.tvx.TvxNextUpCard
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The 10-foot kit's surfaces that need an emulator to be seen.
 *
 * The next-up card is only reachable on a TV after a stream plays to its end,
 * which an offline emulator cannot do — so it is driven here directly, through
 * its real composable, with the countdown and both actions wired to spies.
 *
 * The frame is saved under the app's external files dir for review:
 *
 * ```
 * adb pull /sdcard/Android/data/com.deseneplay/files/tvx-next-up.png
 * ```
 */
@RunWith(AndroidJUnit4::class)
class TvxComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nextUpCard_showsTheQueuedEpisode_andReportsBothActions() {
        val actions = mutableListOf<String>()
        composeRule.setContent {
            DesenePlayTvTheme {
                Surface(color = Ds.colors.background, modifier = Modifier.fillMaxSize()) {
                    TvxNextUpCard(
                        nextEpisodeLabel = "S1 E2 · Genii Împreuna Pentru Totdeauna",
                        secondsLeft = 7,
                        totalSeconds = 10,
                        onPlayNow = { actions += "play" },
                        onDismiss = { actions += "dismiss" },
                        primaryFocus = remember { FocusRequester() },
                    )
                }
            }
        }

        composeRule.onNodeWithText("S1 E2 · Genii Împreuna Pentru Totdeauna").assertIsDisplayed()
        composeRule.onNodeWithText("Se redă automat în 7s").assertIsDisplayed()
        composeRule.onNodeWithText("Redă acum").performClick()
        composeRule.onNodeWithText("Anulează").performClick()

        assertEquals(listOf("play", "dismiss"), actions)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val out = File(context.getExternalFilesDir(null), "tvx-next-up.png")
        FileOutputStream(out).use { stream ->
            composeRule.onRoot().captureToImage().asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        assertTrue("review shot was written to $out", out.length() > 0L)
    }
}
