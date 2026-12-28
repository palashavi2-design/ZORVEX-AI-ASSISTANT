package com.example

import com.example.notifications.SensitiveNotificationFilter
import com.example.security.CommandAllowlist
import com.example.wakeword.WakeWordEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZorvexUnitTests {

    @Test
    fun `wake word detects hey zorvex and extracts trailing command`() {
        assertTrue(WakeWordEngine.containsWakePhrase("Hey ZORVEX"))
        assertTrue(WakeWordEngine.containsWakePhrase("Hey ZORVEX, start study mode"))
        assertFalse(WakeWordEngine.containsWakePhrase("Hello world"))

        val trailing = WakeWordEngine.extractTrailingCommand("Hey ZORVEX, start study mode.")
        assertEquals("start study mode", trailing)
    }

    @Test
    fun `sensitive notification filter redacts otp and password messages`() {
        assertTrue(SensitiveNotificationFilter.containsSensitiveData("Bank Alert", "Your OTP code is 482910"))
        assertTrue(SensitiveNotificationFilter.containsSensitiveData("Security", "Reset password link"))
        assertFalse(SensitiveNotificationFilter.containsSensitiveData("Calendar", "Team sync at 3 PM"))
        assertEquals("HIGH", SensitiveNotificationFilter.classifyPriority("com.phone", "Missed call", "From Alex"))
    }

    @Test
    fun `command allowlist enforces sensitive confirmation and blocks unknown tools`() {
        assertTrue(CommandAllowlist.isAllowed("toggle_flashlight"))
        assertFalse(CommandAllowlist.isAllowed("execute_arbitrary_shell"))
        assertTrue(CommandAllowlist.requiresConfirmation("prepare_sms", confirmationPreferenceEnabled = true))
        assertFalse(CommandAllowlist.requiresConfirmation("get_battery_status", confirmationPreferenceEnabled = true))
    }
}
