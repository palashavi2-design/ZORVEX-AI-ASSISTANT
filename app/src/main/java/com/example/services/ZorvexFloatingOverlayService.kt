package com.example.services

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ZorvexApplication
import com.example.core.AssistantState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class ZorvexFloatingOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null
    private var minimizedOrb: TextView? = null
    private var statusTextView: TextView? = null
    private var responseTextView: TextView? = null
    private var muteButton: TextView? = null
    private var isMinimized = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        if (rootView == null) {
            scope.launch {
                val cfg = (application as ZorvexApplication).container.preferences.settingsFlow.first()
                attachFloatingOverlay(cfg.floatingPosX, cfg.floatingPosY)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNotification() {
        val channelId = "zorvex_floating_overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(channelId, "ZORVEX Floating Mode", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val openIntent = PendingIntent.getActivity(
            this,
            200,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ZORVEX Floating Assistant")
            .setContentText("Draggable 3D Z orb active")
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(4202, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(4202, notification)
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun rgbColorForState(state: AssistantState): Int = when (state) {
        AssistantState.IDLE -> Color.parseColor("#2979FF")
        AssistantState.WAKE_DETECTED -> Color.parseColor("#64F3FF")
        AssistantState.LISTENING -> Color.parseColor("#00E5FF")
        AssistantState.THINKING -> Color.parseColor("#7C4DFF")
        AssistantState.SPEAKING -> Color.parseColor("#00E676")
        AssistantState.ERROR -> Color.parseColor("#FF3D71")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachFloatingOverlay(savedX: Int, savedY: Int) {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val app = application as ZorvexApplication

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            alpha = 0f
            translationY = dp(24).toFloat()
        }

        // Minimized glowing 3D Z Orb
        val orb = TextView(this).apply {
            text = "Z"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 22f
            gravity = Gravity.CENTER
            width = dp(56)
            height = dp(56)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F0040812"))
                setStroke(dp(2), Color.parseColor("#00E5FF"))
            }
            visibility = View.GONE
            setOnClickListener {
                isMinimized = false
                visibility = View.GONE
                expandedPanel?.visibility = View.VISIBLE
            }
        }.also { minimizedOrb = it }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(12), dp(16), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#EA081020"))
                setStroke(dp(2), Color.parseColor("#8800E5FF"))
            }
        }.also { expandedPanel = it }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(this).apply {
            text = "ZORVEX  ≡"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 13f
            setPadding(0, 0, dp(10), 0)
        }

        val statusView = TextView(this).apply {
            text = AssistantState.IDLE.label
            setTextColor(Color.parseColor("#9FB6D4"))
            textSize = 11f
            setPadding(0, 0, dp(10), 0)
        }.also { statusTextView = it }

        val minBtn = TextView(this).apply {
            text = "—"
            setTextColor(Color.parseColor("#64F3FF"))
            textSize = 14f
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                isMinimized = true
                panel.visibility = View.GONE
                orb.visibility = View.VISIBLE
            }
        }

        headerRow.addView(titleView)
        headerRow.addView(statusView)
        headerRow.addView(minBtn)

        val responseView = TextView(this).apply {
            text = "Drag to move • Tap Talk to speak..."
            setTextColor(Color.parseColor("#F0F7FF"))
            textSize = 13f
            maxWidth = dp(260)
            setPadding(0, dp(8), 0, dp(10))
        }.also { responseTextView = it }

        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val talkBtn = TextView(this).apply {
            text = "● TALK"
            setTextColor(Color.parseColor("#040812"))
            textSize = 12f
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#00E5FF"))
            }
            setOnClickListener {
                scope.launch {
                    val settings = app.container.preferences.settingsFlow.first()
                    app.container.assistantCoordinator.startVoiceCommand(settings)
                }
            }
        }

        val muteBtn = TextView(this).apply {
            text = "MUTE"
            setTextColor(Color.parseColor("#F0F7FF"))
            textSize = 12f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#132240"))
            }
            setOnClickListener {
                scope.launch {
                    val current = app.container.preferences.settingsFlow.first().micMuted
                    app.container.preferences.setMicMuted(!current)
                    app.container.wakeWordEngine.setMuted(!current)
                }
            }
        }.also { muteButton = it }

        val closeBtn = TextView(this).apply {
            text = "CLOSE"
            setTextColor(Color.parseColor("#FF3D71"))
            textSize = 12f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#1A1025"))
            }
            setOnClickListener {
                app.container.assistantCoordinator.closeFloatingAssistant()
                stopSelf()
            }
        }

        val spacer1 = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) }
        val spacer2 = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(8), 1) }

        controlsRow.addView(talkBtn)
        controlsRow.addView(spacer1)
        controlsRow.addView(muteBtn)
        controlsRow.addView(spacer2)
        controlsRow.addView(closeBtn)

        panel.addView(headerRow)
        panel.addView(responseView)
        panel.addView(controlsRow)

        container.addView(orb)
        container.addView(panel)

        // Drag support on headerRow and minimizedOrb with position persistence
        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var moved = false

        val dragListener = View.OnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    try {
                        wm.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        scope.launch {
                            app.container.preferences.setFloatingPosition(params.x, params.y)
                        }
                    } else {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        headerRow.setOnTouchListener(dragListener)
        orb.setOnTouchListener(dragListener)

        rootView = container
        wm.addView(container, params)
        container.animate().alpha(1f).translationY(0f).setDuration(240L).start()

        scope.launch {
            app.container.assistantCoordinator.assistantState.collectLatest { state ->
                statusTextView?.text = state.label
                val rgb = rgbColorForState(state)
                (expandedPanel?.background as? GradientDrawable)?.setStroke(dp(2), rgb)
                (minimizedOrb?.background as? GradientDrawable)?.setStroke(dp(2), rgb)
                minimizedOrb?.setTextColor(rgb)
            }
        }
        scope.launch {
            app.container.assistantCoordinator.floatingResponse.collectLatest { text ->
                responseTextView?.text = text.ifBlank { "Drag to move • Tap Talk to speak..." }
            }
        }
        scope.launch {
            app.container.preferences.settingsFlow.collectLatest { settings ->
                muteButton?.text = if (settings.micMuted) "UNMUTE" else "MUTE"
            }
        }
    }

    override fun onDestroy() {
        rootView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
        scope.cancel()
        super.onDestroy()
    }
}
