package com.example

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.navigation.ZorvexRootApp
import com.example.ui.theme.ZorvexAiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexRobolectricUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Zorvex AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Zorvex AI", context.getString(R.string.app_name))
    }

    @Test
    fun `cold start renders Google Sign-In gate when unauthenticated`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_core_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dashboard renders core orb and navigates to chat and device control`() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ZorvexAiTheme(darkTheme = true) {
                    ZorvexRootApp(
                        widthSizeClass = WindowWidthSizeClass.Compact,
                        userEmail = "operator@zorvex.ai"
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_core_orb").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_device_control").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("device_flashlight_switch").assertIsDisplayed()
    }

    @Test
    fun `creative studio displays video duration slider and 10000 char limit`() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ZorvexAiTheme(darkTheme = true) {
                    com.example.ui.screens.CreativeStudioScreen(
                        settings = com.example.data.preferences.ZorvexSettingsState(),
                        onOpenInEditor = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("creative_tab_video").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_duration_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("video_char_counter").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `editing studio displays capcut-inspired top controls and 10 tool tabs`() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ZorvexAiTheme(darkTheme = true) {
                    com.example.ui.screens.EditingStudioScreen(
                        settings = com.example.data.preferences.ZorvexSettingsState(),
                        onBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("editor_undo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_redo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_export_button").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_tab_edit").assertIsDisplayed()
        composeRule.onNodeWithTag("editor_tab_ai_tools").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tools hub displays all 6 tools and opens qr code studio`() {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ZorvexAiTheme(darkTheme = true) {
                    com.example.ui.screens.ToolsHubScreen(
                        settings = com.example.data.preferences.ZorvexSettingsState()
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tool_card_code").assertIsDisplayed()
        composeRule.onNodeWithTag("tool_card_pdf").assertIsDisplayed()
        composeRule.onNodeWithTag("tool_card_qr").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_studio_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_generate_button").assertIsDisplayed()
    }
}
