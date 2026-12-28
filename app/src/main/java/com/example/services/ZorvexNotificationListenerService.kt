package com.example.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.ZorvexApplication
import com.example.data.local.NotificationRecordEntity
import com.example.notifications.SensitiveNotificationFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZorvexNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val rawBody = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        if (rawTitle.isBlank() && rawBody.isBlank()) return

        val app = application as? ZorvexApplication ?: return
        val appLabel = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }

        val isSensitive = SensitiveNotificationFilter.containsSensitiveData(rawTitle, rawBody)
        val priority = SensitiveNotificationFilter.classifyPriority(pkg, rawTitle, rawBody)

        val safeTitle = if (isSensitive) "Protected Notification" else rawTitle
        val safeBody = if (isSensitive) {
            "[Sensitive OTP / Password / Code redacted by ZORVEX Privacy Filter]"
        } else {
            rawBody
        }

        scope.launch {
            val settings = app.container.preferences.settingsFlow.first()
            if (pkg in settings.filteredNotificationPackages) return@launch

            app.container.database.notificationDao().insertNotification(
                NotificationRecordEntity(
                    packageName = pkg,
                    appLabel = appLabel,
                    title = safeTitle,
                    body = safeBody,
                    priority = priority,
                    isRedacted = isSensitive,
                    postedAt = sbn.postTime
                )
            )

            if (settings.speakNotificationsAloud && !isSensitive && priority == "HIGH") {
                app.container.voiceEngine.speak(
                    "High priority notification from $appLabel: $safeTitle",
                    settings.language,
                    settings.voiceSpeed
                )
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
