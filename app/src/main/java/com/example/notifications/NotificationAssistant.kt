package com.example.notifications

import com.example.ai.GeminiAiEngine
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationRecordEntity
import com.example.data.preferences.ZorvexSettingsState
import kotlinx.coroutines.flow.Flow

object SensitiveNotificationFilter {
    private val SENSITIVE_PATTERNS = listOf(
        Regex("\\b\\d{4,8}\\b.*(otp|code|pin|verification|passcode)", RegexOption.IGNORE_CASE),
        Regex("(otp|one[- ]time|verification code|cvv|pin|password|secret)\\b", RegexOption.IGNORE_CASE)
    )

    fun containsSensitiveData(title: String, body: String): Boolean {
        val combined = "$title $body"
        return SENSITIVE_PATTERNS.any { it.containsMatchIn(combined) }
    }

    fun classifyPriority(packageName: String, title: String, body: String): String {
        val combined = "$title $body".lowercase()
        return when {
            containsSensitiveData(title, body) -> "HIGH"
            "urgent" in combined || "missed call" in combined || "alarm" in combined || "calendar" in combined -> "HIGH"
            "promo" in combined || "sale" in combined || "offer" in combined -> "LOW"
            else -> "NORMAL"
        }
    }
}

class NotificationAssistant(
    private val notificationDao: NotificationDao,
    private val geminiAiEngine: GeminiAiEngine
) {
    val notificationsFlow: Flow<List<NotificationRecordEntity>> = notificationDao.observeNotifications()

    suspend fun summarizeSafeNotifications(settings: ZorvexSettingsState): String {
        val recent = notificationDao.getRecentNotifications()
            .filter { !it.isRedacted && it.packageName !in settings.filteredNotificationPackages }
            .take(20)
        if (recent.isEmpty()) {
            return "No non-sensitive notifications captured yet. Ensure Notification Access is enabled if you want ZORVEX to summarize alerts."
        }
        val digest = recent.joinToString("\n") { "[${it.priority}] ${it.appLabel}: ${it.title} — ${it.body}" }
        val prompt = "Provide a concise priority briefing of these device notifications. Do not invent missing details:\n$digest"
        return geminiAiEngine.chatWithTools(prompt, emptyList(), settings, {}).text
    }

    suspend fun clearHistory() = notificationDao.clearAll()
}
