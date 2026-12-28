package com.example.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ZorvexApplication
import com.example.core.AssistantState
import com.example.wakeword.WakeWordStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ZorvexBackgroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ZorvexApplication
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    app.container.preferences.setBackgroundModeEnabled(false)
                    app.container.preferences.setWakeWordEnabled(false)
                }
                app.container.wakeWordEngine.stop()
                _isRunning.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                serviceScope.launch {
                    val current = app.container.preferences.settingsFlow.first().micMuted
                    val next = !current
                    app.container.preferences.setMicMuted(next)
                    app.container.wakeWordEngine.setMuted(next)
                    updateNotification(muted = next)
                }
                return START_STICKY
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(muted = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _isRunning.value = true
        serviceScope.launch {
            val settings = app.container.preferences.settingsFlow.first()
            app.container.wakeWordEngine.setMuted(settings.micMuted)
            updateNotification(muted = settings.micMuted)
        }

        app.container.wakeWordEngine.start { trailingCommand ->
            handleWakeDetected(app, trailingCommand)
        }

        return START_STICKY
    }

    private fun handleWakeDetected(app: ZorvexApplication, trailingCommand: String?) {
        serviceScope.launch {
            val settings = app.container.preferences.settingsFlow.first()
            app.container.assistantCoordinator.onWakeWordTriggered(
                trailingCommand = trailingCommand,
                settings = settings
            )
            if (settings.floatingAssistantEnabled && Settings.canDrawOverlays(this@ZorvexBackgroundService)) {
                val overlayIntent = Intent(this@ZorvexBackgroundService, ZorvexFloatingOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(overlayIntent)
                } else {
                    startService(overlayIntent)
                }
            }
        }
    }

    private fun updateNotification(muted: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(muted))
    }

    private fun buildNotification(muted: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, ZorvexBackgroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val muteIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, ZorvexBackgroundService::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val statusText = if (muted) {
            "Microphone Muted • Tap Unmute to resume Hey ZORVEX"
        } else {
            "Mic Active • Listening locally for 'Hey ZORVEX'"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ZORVEX Silent Background Engine")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (muted) "Unmute Mic" else "Mute Mic", muteIntent)
            .addAction(0, "Stop Background Mode", stopIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.bg_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.bg_service_channel_desc)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        val app = application as? ZorvexApplication
        app?.container?.wakeWordEngine?.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.zorvex.ACTION_STOP_BG"
        const val ACTION_TOGGLE_MUTE = "com.example.zorvex.ACTION_TOGGLE_MUTE"
        private const val CHANNEL_ID = "zorvex_background_engine"
        private const val NOTIFICATION_ID = 4101

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, ZorvexBackgroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ZorvexBackgroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
