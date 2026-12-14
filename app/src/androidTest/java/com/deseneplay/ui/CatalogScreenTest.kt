package com.deseneplay.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.deseneplay.ui.design.DesenePlayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogScreen_showsFilmCards() {
        composeRule.setContent {
            DesenePlayTheme {
                // TODO: wire a fake CatalogViewModel with test data once HiltAndroidTest is set up
            }
        }
    }
}
