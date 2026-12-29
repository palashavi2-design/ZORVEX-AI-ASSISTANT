package com.example.plugins

/**
 * Modular Android App Plugin contract for ZORVEX AI.
 * Currently scoped exclusively to the YouTube plugin (`YouTubeAppPlugin`).
 */
enum class PluginActionCategory(val label: String) {
    OPEN_HOME("Open App"),
    SEARCH("Search"),
    PLAY_VIDEO("Play Video"),
    SHORTS("Shorts"),
    SUBSCRIPTIONS("Subscriptions"),
    CHANNEL("Channel")
}

data class AppPluginMetadata(
    val id: String,
    val name: String,
    val targetPackage: String,
    val version: String,
    val description: String,
    val supportedActions: List<PluginActionCategory>,
    val complianceNote: String
)

data class AppPluginTargetStatus(
    val isPackageInstalled: Boolean,
    val installedVersionName: String?,
    val deliveryMode: String
)

data class AppPluginResult(
    val success: Boolean,
    val summary: String,
    val usedFallbackBrowser: Boolean = false
)

interface ZorvexAppPlugin {
    val metadata: AppPluginMetadata
    fun inspectTargetStatus(): AppPluginTargetStatus
    suspend fun executeAction(action: PluginActionCategory, queryOrUrl: String = ""): AppPluginResult
}

/**
 * Central plugin registry containing ONLY the YouTube plugin as requested.
 */
class AppPluginRegistry(
    val youTubePlugin: YouTubeAppPlugin
) {
    val plugins: List<ZorvexAppPlugin> = listOf(youTubePlugin)

    fun findById(id: String): ZorvexAppPlugin? = plugins.firstOrNull { it.metadata.id == id }
}
