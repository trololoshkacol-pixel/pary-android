package com.pary.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies startup, onboarding, and entry into the main academic workspace on Android. */
@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityStartsAndCanEnterTheMainWorkspace() {
        composeRule.onNodeWithText("Pary").assertIsDisplayed()
        composeRule.onNodeWithText("Пропустить").performClick()
        composeRule.onNodeWithText("Главная").assertIsDisplayed()
    }
}
