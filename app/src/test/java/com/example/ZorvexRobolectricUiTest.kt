package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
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
    fun `dashboard renders core orb and navigates to chat and device control`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_core_orb").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_device_control").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("device_flashlight_switch").assertIsDisplayed()
    }
}
