package com.example.security

enum class CommandRiskLevel {
    SAFE_READ,
    DEVICE_TOGGLE,
    SENSITIVE_CONFIRMATION
}

data class AllowlistedCommand(
    val name: String,
    val description: String,
    val riskLevel: CommandRiskLevel
)

object CommandAllowlist {
    val registry: Map<String, AllowlistedCommand> = listOf(
        AllowlistedCommand("toggle_flashlight", "Turn device flashlight ON or OFF", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("get_battery_status", "Read battery percentage, health, and charging status", CommandRiskLevel.SAFE_READ),
        AllowlistedCommand("adjust_volume", "Adjust media, ring, alarm, or notification volume", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("set_brightness", "Adjust screen brightness when WRITE_SETTINGS is granted", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("open_system_settings", "Open Wi-Fi, Bluetooth, DND, or Display system settings", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("launch_app", "Launch an installed application by name", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("create_alarm_or_reminder", "Create an alarm or schedule a reminder notification", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("toggle_dnd", "Enable or disable Do Not Disturb when permitted", CommandRiskLevel.SENSITIVE_CONFIRMATION),
        AllowlistedCommand("prepare_call", "Open phone dialer with a number (user confirmation required)", CommandRiskLevel.SENSITIVE_CONFIRMATION),
        AllowlistedCommand("prepare_sms", "Open SMS composer with recipient and message (user confirmation required)", CommandRiskLevel.SENSITIVE_CONFIRMATION),
        AllowlistedCommand("run_routine", "Execute a saved ZORVEX automation routine", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("save_memory", "Save a user preference or note to AI Memory", CommandRiskLevel.SAFE_READ),
        AllowlistedCommand("control_smart_home", "Control a paired Home Assistant entity", CommandRiskLevel.SENSITIVE_CONFIRMATION),
        AllowlistedCommand("youtube_plugin_action", "Open, search, or play content using the YouTube App Plugin", CommandRiskLevel.DEVICE_TOGGLE),
        AllowlistedCommand("youtube_studio_manage", "Modify authenticated YouTube video title, description, tags, privacy settings, or captions", CommandRiskLevel.SENSITIVE_CONFIRMATION)
    ).associateBy { it.name }

    fun isAllowed(functionName: String): Boolean = registry.containsKey(functionName)

    fun requiresConfirmation(functionName: String, confirmationPreferenceEnabled: Boolean): Boolean {
        val cmd = registry[functionName] ?: return true
        return confirmationPreferenceEnabled && cmd.riskLevel == CommandRiskLevel.SENSITIVE_CONFIRMATION
    }
}
