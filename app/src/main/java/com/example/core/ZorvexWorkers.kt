package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.ZorvexApplication

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString(KEY_TITLE) ?: "ZORVEX Reminder"
        showReminderNotification(applicationContext, title)
        return Result.success()
    }

    companion object {
        const val KEY_TITLE = "reminder_title"
        private const val CHANNEL_ID = "zorvex_reminders"

        fun showReminderNotification(context: Context, title: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                )
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("ZORVEX AI Reminder")
                .setContentText(title)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            nm.notify((System.currentTimeMillis() % 10000).toInt(), notification)
        }
    }
}

class RoutineScheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val routineId = inputData.getLong(KEY_ROUTINE_ID, -1L)
        if (routineId <= 0L) return Result.failure()
        val app = applicationContext as? ZorvexApplication ?: return Result.failure()
        val routine = app.container.database.automationDao().getEnabledRoutines()
            .firstOrNull { it.id == routineId } ?: return Result.success()
        app.container.automationEngine.executeRoutine(routine)
        return Result.success()
    }

    companion object {
        const val KEY_ROUTINE_ID = "routine_id"
    }
}
