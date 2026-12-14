package com.deseneplay.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.domain.models.AgeRating
import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Episode
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsChannelTint
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.DesenePlayTheme
import com.deseneplay.ui.design.badgeColor
import com.deseneplay.ui.design.components.DsBadge
import com.deseneplay.ui.design.components.DsButton
import com.deseneplay.ui.design.components.DsButtonVariant
import com.deseneplay.ui.design.components.DsEmptyState
import com.deseneplay.ui.design.components.DsMetaChip
import com.deseneplay.ui.design.components.DsProgressTrack
import com.deseneplay.ui.design.components.DsSearchField
import com.deseneplay.ui.design.components.DsTextToggle
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.screens.CollapsibleDescription
import com.deseneplay.ui.screens.EpisodeListSection
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The design-system surfaces the phone screens render after the adoption pass:
 * the episode toolbar's [com.deseneplay.ui.design.components.DsSearchField] and
 * the description [com.deseneplay.ui.design.components.DsTextToggle].
 *
 * These are the pieces a phone emulator would otherwise be needed to see; the
 * tests drive them through their real composables rather than around them.
 */
@RunWith(AndroidJUnit4::class)
class DsComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun episode(season: Int, number: Int, name: String) = Episode(
        id = "e$season-$number",
        showId = "show-1",
        season = season,
        number = number,
        name = name,
        mediaUrl = "",
        runtimeSeconds = 600,
        completed = false,
        available = true,
    )

    @Test
    fun collapsibleDescription_expandsAndCollapsesThroughDsTextToggle() {
        composeRule.setContent {
            DesenePlayTheme {
                CollapsibleDescription(description = "Descriere lungă. ".repeat(30))
            }
        }

        composeRule.onNodeWithText("Citește tot").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Vezi mai puțin").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Citește tot").assertIsDisplayed()
    }

    @Test
    fun episodeListSearch_filtersThroughDsSearchField() {
        composeRule.setContent {
            DesenePlayTheme {
                EpisodeListSection(
                    episodes = listOf(
                        episode(season = 1, number = 1, name = "Episodul Unu"),
                        episode(season = 1, number = 2, name = "Episodul Doi"),
                    ),
                    onPlay = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Episodul Unu").assertIsDisplayed()
        composeRule.onNodeWithText("Episodul Doi").assertIsDisplayed()

        composeRule.onNode(hasSetTextAction()).performTextInput("Unu")

        composeRule.onNodeWithText("Episodul Unu").assertIsDisplayed()
        composeRule.onNodeWithText("Episodul Doi").assertDoesNotExist()
    }

    @Test
    fun episodeListSearch_clearsBackToTheFullSeason() {
        composeRule.setContent {
            DesenePlayTheme {
                EpisodeListSection(
                    episodes = listOf(episode(season = 2, number = 3, name = "Episodul Trei")),
                    onPlay = { _, _ -> },
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("zzz")
        composeRule.onNodeWithText("Episodul Trei").assertDoesNotExist()

        // The clear button next to the field is the only icon button in the
        // toolbar, so a content-description lookup lands on it.
        composeRule.onNodeWithContentDescription("Șterge").performClick()
        composeRule.onNodeWithText("Episodul Trei").assertIsDisplayed()
    }

    @Test
    fun searchField_toolbarVariant_acceptsTextAndShowsThePlaceholderWhenEmpty() {
        val typed = mutableListOf<String>()
        composeRule.setContent {
            var text by remember { mutableStateOf("") }
            DesenePlayTheme {
                DsSearchField(
                    value = text,
                    onValueChange = {
                        text = it
                        typed += it
                    },
                    placeholder = "Caută un desen",
                )
            }
        }

        composeRule.onNodeWithText("Caută un desen").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("jetix")
        composeRule.onNodeWithText("jetix").assertIsDisplayed()
        composeRule.onNodeWithText("Caută un desen").assertDoesNotExist()
        assertTrue("typed text reached the callback", typed.contains("jetix"))
    }

    @Test
    fun emptyState_drawsItsDashedPanelAndCopy() {
        composeRule.setContent {
            DesenePlayTheme {
                Surface(color = Ds.colors.background, modifier = Modifier.fillMaxSize()) {
                    DsEmptyState(
                        title = "Nu am găsit desene",
                        message = "Încearcă alte filtre.",
                        kicker = "Niciun rezultat",
                        action = { DsButton(onClick = {}) { Text("Vezi tot catalogul") } },
                    )
                }
            }
        }

        composeRule.onNodeWithText("NICIUN REZULTAT").assertIsDisplayed()
        composeRule.onNodeWithText("Nu am găsit desene").assertIsDisplayed()
        composeRule.onNodeWithText("Vezi tot catalogul").assertIsDisplayed()
    }

    /**
     * Renders the detail-screen surfaces the adoption pass rebuilt — the age
     * badge, metadata chips, progress track, both button variants and the
     * episode toolbar — and saves the frame under the app's external files dir
     * so the phone layout can be reviewed without a phone emulator:
     *
     * ```
     * adb pull /sdcard/Android/data/com.deseneplay/files/ds-detail-surfaces.png
     * ```
     */
    @Test
    fun phoneDetailSurfaces_renderAndSaveReviewShot() {
        composeRule.setContent {
            DesenePlayTheme {
                // The screens sit inside the shell's Scaffold; the Surface is what
                // gives text its content colour, so the shot needs it too.
                Surface(color = Ds.colors.background, modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(DsSpace.Lg),
                    verticalArrangement = Arrangement.spacedBy(DsSpace.Sm),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(DsSpace.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DsBadge(text = AgeRating.R6.label, color = AgeRating.R6.badgeColor())
                        DsMetaChip(text = "2019")
                        DsMetaChip(
                            text = DsChannelTint.displayName(Channel.Jetix),
                            color = DsChannelTint.of(Channel.Jetix).accent,
                        )
                    }
                    DsProgressTrack(fraction = 0.42f, modifier = Modifier.fillMaxWidth())
                    DsButton(
                        onClick = {},
                        variant = DsButtonVariant.Primary,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(AppIcons.Play, contentDescription = null) },
                    ) {
                        Text("Vizionează acum")
                    }
                    DsButton(
                        onClick = {},
                        variant = DsButtonVariant.Glass,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                    ) {
                        Text("Adaugă în listă")
                    }
                    DsTextToggle(text = "Citește tot", onClick = {})
                    EpisodeListSection(
                        episodes = listOf(
                            episode(season = 1, number = 1, name = "Episodul Unu"),
                            episode(season = 1, number = 2, name = "Episodul Doi"),
                        ),
                        onPlay = { _, _ -> },
                    )
                }
                }
            }
        }

        composeRule.onNodeWithText("Vizionează acum").assertIsDisplayed()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val out = File(context.getExternalFilesDir(null), "ds-detail-surfaces.png")
        FileOutputStream(out).use { stream ->
            composeRule.onRoot().captureToImage().asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        assertTrue("review shot was written to $out", out.length() > 0L)
    }
}
