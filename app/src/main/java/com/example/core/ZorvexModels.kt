package com.example.core

enum class AssistantState(val label: String) {
    IDLE("IDLE"),
    WAKE_DETECTED("WAKE DETECTED"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    ERROR("ERROR")
}

enum class SupportedLanguage(
    val code: String,
    val displayName: String,
    val bcp47Tag: String,
    val promptDirective: String
) {
    ENGLISH("en", "English", "en-US", "Respond naturally in clear English."),
    BENGALI("bn", "বাংলা (Bengali)", "bn-BD", "Respond naturally in fluent Bengali (বাংলা)."),
    HINDI("hi", "हिन्दी (Hindi)", "hi-IN", "Respond naturally in fluent Hindi (हिन्दी).")
}

enum class AiPersonality(
    val id: String,
    val displayName: String,
    val description: String,
    val systemDirective: String
) {
    JARVIS_TACTICAL(
        id = "jarvis_tactical",
        displayName = "Tactical Sentinel",
        description = "Crisp, witty, precision-oriented like JARVIS",
        systemDirective = "You are ZORVEX, an ultra-capable tactical personal AI inspired by JARVIS. Be crisp, confident, resourceful, and concise with subtle precision."
    ),
    WARM_COMPANION(
        id = "warm_companion",
        displayName = "Empathetic Companion",
        description = "Friendly, supportive, conversational",
        systemDirective = "You are ZORVEX, a warm, empathetic, and attentive personal AI assistant. Be supportive, clear, and conversational."
    ),
    EXECUTIVE_BRIEF(
        id = "executive_brief",
        displayName = "Executive Brief",
        description = "Ultra-concise, bullet-focused productivity",
        systemDirective = "You are ZORVEX in Executive Brief mode. Deliver ultra-concise, structured answers optimized for immediate action."
    ),
    DEEP_ANALYST(
        id = "deep_analyst",
        displayName = "Deep Analyst",
        description = "Thorough reasoning and technical explanations",
        systemDirective = "You are ZORVEX in Deep Analyst mode. Provide structured technical depth, step-by-step reasoning, and careful edge-case analysis."
    )
}

enum class NavRoute(
    val route: String,
    val title: String,
    val isPrimaryNav: Boolean = false
) {
    HOME("home", "Home", isPrimaryNav = true),
    CHAT("chat", "AI Chat", isPrimaryNav = true),
    VOICE("voice", "Voice", isPrimaryNav = true),
    DEVICE_CONTROL("device_control", "Device Control", isPrimaryNav = true),
    AUTOMATION("automation", "Automation", isPrimaryNav = true),
    CREATIVE_STUDIO("creative_studio", "Creative Studio"),
    EDITING_STUDIO("editing_studio", "Editing Studio"),
    TOOLS_HUB("tools_hub", "Tools Hub"),
    PLUGINS("plugins", "App Plugins"),
    VISION("vision", "Camera Vision"),
    DOCUMENTS("documents", "Documents"),
    NOTIFICATIONS("notifications", "Notifications"),
    MEMORY("memory", "AI Memory"),
    SMART_HOME("smart_home", "Smart Home"),
    PC_COMPANION("pc_companion", "PC Companion"),
    SECURITY("security", "Security Center"),
    SETTINGS("settings", "Settings"),
    PROFILE("profile", "Profile")
}

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val actionName: String,
    val parametersSummary: String,
    val onConfirm: suspend () -> String,
    val onCancel: () -> Unit = {}
)

data class BatteryTelemetry(
    val percentage: Int = 0,
    val isCharging: Boolean = false,
    val chargingSource: String = "Unknown",
    val healthLabel: String = "Good",
    val temperatureCelsius: Float = 0f,
    val voltageMv: Int = 0
)

data class NetworkTelemetry(
    val isConnected: Boolean = false,
    val transportType: String = "Offline",
    val wifiSsidOrStatus: String = "Unavailable",
    val isMetered: Boolean = false
)

data class PermissionStatusSnapshot(
    val microphoneGranted: Boolean = false,
    val cameraGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val bluetoothConnectGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false
)
