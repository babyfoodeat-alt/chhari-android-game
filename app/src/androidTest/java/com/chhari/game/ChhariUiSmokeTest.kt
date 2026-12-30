package com.chhari.game

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

/**
 * Basic Compose UI smoke test verifying launch into the Chhari app.
 */
class ChhariUiSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun splashScreen_displaysChhariTitle() {
        composeRule.onNodeWithText("CHHARI").assertExists()
    }
}
