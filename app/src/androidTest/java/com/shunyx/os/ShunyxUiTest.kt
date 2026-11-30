package com.shunyx.os

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shunyx.os.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShunyxUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreen_loadsAndDisplaysCyberDashboardAndImportedApps() {
        composeRule.onNodeWithText("SHUNYX OS").assertIsDisplayed()
        composeRule.onNodeWithText("IMPORTED APPS").assertIsDisplayed()
        composeRule.onNodeWithText("BATTERY").assertIsDisplayed()
        composeRule.onNodeWithText("NETWORK").assertIsDisplayed()
    }

    @Test
    fun hudAndControlCenter_navigationWorks() {
        composeRule.onNodeWithContentDescription("HUD").performClick()
        composeRule.onNodeWithText("SHUNYX // CYBER HUD").assertIsDisplayed()
        composeRule.onNodeWithText("BATTERY CORE").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Ctrl").performClick()
        composeRule.onNodeWithText("SHUNYX CONTROL CENTER").assertIsDisplayed()
        composeRule.onNodeWithText("FLASHLIGHT").assertIsDisplayed()
    }

    @Test
    fun terminalScreen_executesCommandsAndNavigates() {
        composeRule.onNodeWithContentDescription("Term").performClick()
        composeRule.onNodeWithText("SHUNYX // CYBER CORE").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Terminal command input")
            .performTextInput("help")
        composeRule.onNodeWithContentDescription("Execute command").performClick()
        composeRule.onNodeWithText("SHUNYX PHASE 2 COMMANDS").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Terminal command input")
            .performTextInput("hud")
        composeRule.onNodeWithContentDescription("Execute command").performClick()
        composeRule.onNodeWithText("SHUNYX // CYBER HUD").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_matrixTogglePersistsAcrossActivityRecreation() {
        composeRule.onNodeWithContentDescription("Sets").performClick()
        composeRule.onNodeWithText("APP SECURITY").assertIsDisplayed()
        composeRule.onNodeWithText("Matrix Effects").assertIsDisplayed()

        val matrixSwitch = composeRule.onAllNodes(isToggleable()).onFirst()
        matrixSwitch.assertIsOn()
        matrixSwitch.performClick()
        matrixSwitch.assertIsOff()

        runBlocking {
            val prefs = SettingsDataStore(composeRule.activity.applicationContext)
                .preferencesFlow
                .first()
            assertFalse(prefs.matrixEnabled)
        }

        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithContentDescription("Sets").performClick()
        composeRule.onAllNodes(isToggleable()).onFirst().assertIsOff()
    }
}
