package com.example.ui

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.ai.LiveConnectionState
import com.example.automation.RoutineStep
import com.example.core.AiPersonality
import com.example.core.AssistantState
import com.example.core.BatteryTelemetry
import com.example.core.NetworkTelemetry
import com.example.core.PendingConfirmation
import com.example.core.PermissionStatusSnapshot
import com.example.core.SupportedLanguage
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.RoutineLogEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.devicecontrol.InstalledAppInfo
import com.example.devicecontrol.VolumeSnapshot
import com.example.services.ZorvexBackgroundService
import com.example.services.ZorvexFloatingOverlayService
import com.example.wakeword.WakeWordStatus
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ZorvexViewModel"

sealed interface ChatSendState {
    data object Idle : ChatSendState
    data object Loading : ChatSendState
    data class Streaming(val partialText: String) : ChatSendState
    data class Error(val message: String) : ChatSendState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ZorvexViewModel(application: Application) : AndroidViewModel(application) {

    val container = (application as ZorvexApplication).container
    private val chatDao = container.database.chatDao()

    val settings: StateFlow<ZorvexSettingsState> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ZorvexSettingsState())

    val assistantState: StateFlow<AssistantState> = container.assistantCoordinator.assistantState
    val floatingVisible: StateFlow<Boolean> = container.assistantCoordinator.floatingVisible
    val floatingTranscript: StateFlow<String> = container.assistantCoordinator.floatingTranscript
    val floatingResponse: StateFlow<String> = container.assistantCoordinator.floatingResponse
    val pendingConfirmation: StateFlow<PendingConfirmation?> = container.assistantCoordinator.pendingConfirmation

    val wakeWordStatus: StateFlow<WakeWordStatus> = container.wakeWordEngine.status
    val wakeMicLevel: StateFlow<Float> = container.wakeWordEngine.micLevel
    val wakeLastHeard: StateFlow<String> = container.wakeWordEngine.lastHeard
    val backgroundServiceRunning: StateFlow<Boolean> = ZorvexBackgroundService.isRunning

    val isVoiceListening: StateFlow<Boolean> = container.voiceEngine.isListening
    val isVoiceSpeaking: StateFlow<Boolean> = container.voiceEngine.isSpeaking
    val voiceAmplitude: StateFlow<Float> = container.voiceEngine.amplitude
    val voicePartial: StateFlow<String> = container.voiceEngine.partialTranscript
    val liveConnectionState: StateFlow<LiveConnectionState> = container.geminiLiveManager.connectionState

    val chatSessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    private val _tempMessages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())

    val activeMessages: StateFlow<List<ChatMessageEntity>> = combine(
        _activeSessionId,
        settings,
        _tempMessages
    ) { sessionId, cfg, tempList ->
        Triple(sessionId, cfg.temporaryChatMode, tempList)
    }.flatMapLatest { (sessionId, isTemp, tempList) ->
        if (isTemp) {
            flowOf(tempList)
        } else if (sessionId != null) {
            chatDao.observeMessages(sessionId)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatSendState = MutableStateFlow<ChatSendState>(ChatSendState.Idle)
    val chatSendState: StateFlow<ChatSendState> = _chatSendState.asStateFlow()

    // Telemetry & Device Control State
    private val _battery = MutableStateFlow(container.deviceControlEngine.readBatteryTelemetry())
    val battery: StateFlow<BatteryTelemetry> = _battery.asStateFlow()

    private val _network = MutableStateFlow(container.deviceControlEngine.readNetworkTelemetry())
    val network: StateFlow<NetworkTelemetry> = _network.asStateFlow()

    private val _permissions = MutableStateFlow(container.permissionManager.snapshot())
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    private val _volumes = MutableStateFlow(container.deviceControlEngine.readVolumes())
    val volumes: StateFlow<VolumeSnapshot> = _volumes.asStateFlow()

    private val _brightnessPercent = MutableStateFlow(container.deviceControlEngine.readBrightnessPercent())
    val brightnessPercent: StateFlow<Int> = _brightnessPercent.asStateFlow()

    private val _flashlightOn = MutableStateFlow(container.deviceControlEngine.isFlashlightOn)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _dndEnabled = MutableStateFlow(container.deviceControlEngine.isDndEnabled())
    val dndEnabled: StateFlow<Boolean> = _dndEnabled.asStateFlow()

    private val _bluetoothStatus = MutableStateFlow(container.deviceControlEngine.readBluetoothStatus())
    val bluetoothStatus: StateFlow<String> = _bluetoothStatus.asStateFlow()

    private val _locationStatus = MutableStateFlow("Tap Check Location to read")
    val locationStatus: StateFlow<String> = _locationStatus.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _deviceStatusMessage = MutableStateFlow<String?>(null)
    val deviceStatusMessage: StateFlow<String?> = _deviceStatusMessage.asStateFlow()

    private val _hardwareSummary = MutableStateFlow(container.deviceControlEngine.readDeviceHardwareSummary())
    val hardwareSummary: StateFlow<String> = _hardwareSummary.asStateFlow()

    // Automation State
    val routines: StateFlow<List<AutomationRoutineEntity>> = container.automationEngine.routinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routineLogs: StateFlow<List<RoutineLogEntity>> = container.automationEngine.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val sessions = chatDao.observeSessions().first()
            if (sessions.isNotEmpty() && _activeSessionId.value == null) {
                _activeSessionId.value = sessions.first().id
            }
        }
        refreshTelemetry()
    }

    fun refreshTelemetry() {
        _battery.value = container.deviceControlEngine.readBatteryTelemetry()
        _network.value = container.deviceControlEngine.readNetworkTelemetry()
        _permissions.value = container.permissionManager.snapshot()
        _volumes.value = container.deviceControlEngine.readVolumes()
        _brightnessPercent.value = container.deviceControlEngine.readBrightnessPercent()
        _flashlightOn.value = container.deviceControlEngine.isFlashlightOn
        _dndEnabled.value = container.deviceControlEngine.isDndEnabled()
        _bluetoothStatus.value = container.deviceControlEngine.readBluetoothStatus()
        _hardwareSummary.value = container.deviceControlEngine.readDeviceHardwareSummary()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = container.deviceControlEngine.queryLaunchableApps()
        }
    }

    fun selectSession(sessionId: Long) {
        _activeSessionId.value = sessionId
    }

    fun createNewSession() {
        viewModelScope.launch {
            if (settings.value.temporaryChatMode) {
                _tempMessages.value = emptyList()
                return@launch
            }
            val id = chatDao.insertSession(
                ChatSessionEntity(
                    title = "New Conversation",
                    languageCode = settings.value.language.code
                )
            )
            _activeSessionId.value = id
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            chatDao.deleteMessagesForSession(sessionId)
            chatDao.deleteSession(sessionId)
            if (_activeSessionId.value == sessionId) {
                val remaining = chatDao.observeSessions().first()
                _activeSessionId.value = remaining.firstOrNull()?.id
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            chatDao.clearAllMessages()
            chatDao.clearAllSessions()
            _tempMessages.value = emptyList()
            _activeSessionId.value = null
        }
    }

    fun sendChatMessage(rawPrompt: String, speakReply: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        viewModelScope.launch {
            val cfg = settings.value
            val isTemp = cfg.temporaryChatMode
            val sessionId = if (isTemp) {
                0L
            } else {
                _activeSessionId.value ?: chatDao.insertSession(
                    ChatSessionEntity(title = prompt.take(36), languageCode = cfg.language.code)
                ).also { _activeSessionId.value = it }
            }

            val userMsg = ChatMessageEntity(sessionId = sessionId, role = "user", content = prompt)
            val priorMessages = if (isTemp) {
                _tempMessages.value
            } else {
                chatDao.getMessagesSnapshot(sessionId)
            }

            if (isTemp) {
                _tempMessages.value = _tempMessages.value + userMsg
            } else {
                chatDao.insertMessage(userMsg)
                if (priorMessages.isEmpty()) {
                    chatDao.updateSession(sessionId, prompt.take(36), System.currentTimeMillis())
                }
            }

            val historyContent = priorMessages.takeLast(12).map { msg ->
                content(if (msg.role == "user") "user" else "model") { text(msg.content) }
            }

            _chatSendState.value = ChatSendState.Loading
            container.assistantCoordinator.setState(AssistantState.THINKING)

            try {
                // Check direct routine trigger first
                val routineResult = container.automationEngine.tryMatchVoiceRoutine(prompt)
                val finalReply: String
                val toolLabel: String?

                if (routineResult != null) {
                    finalReply = routineResult
                    toolLabel = "Routine Executed"
                } else {
                    val outcome = container.geminiAiEngine.chatWithTools(
                        userPrompt = prompt,
                        history = historyContent,
                        settings = cfg,
                        onStreamingText = { partial ->
                            _chatSendState.value = ChatSendState.Streaming(partial)
                        }
                    )
                    finalReply = outcome.text
                    toolLabel = outcome.toolActions.takeIf { it.isNotEmpty() }?.joinToString(" • ")
                    if (outcome.pendingConfirmation != null) {
                        container.assistantCoordinator.postConfirmation(outcome.pendingConfirmation)
                    }
                }

                val modelMsg = ChatMessageEntity(
                    sessionId = sessionId,
                    role = "model",
                    content = finalReply,
                    toolActionLabel = toolLabel
                )
                if (isTemp) {
                    _tempMessages.value = _tempMessages.value + modelMsg
                } else {
                    chatDao.insertMessage(modelMsg)
                    chatDao.updateSession(sessionId, prompt.take(36), System.currentTimeMillis())
                }

                _chatSendState.value = ChatSendState.Idle
                if (speakReply && !cfg.micMuted) {
                    container.assistantCoordinator.setState(AssistantState.SPEAKING)
                    container.voiceEngine.speak(finalReply, cfg.language, cfg.voiceSpeed)
                }
                container.assistantCoordinator.setState(AssistantState.IDLE)
                refreshTelemetry()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatSendState.value = ChatSendState.Error("Gemini request timed out. Please retry.")
                container.assistantCoordinator.setState(AssistantState.ERROR)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatSendState.value = ChatSendState.Error(e.localizedMessage ?: "Failed to get Gemini response.")
                container.assistantCoordinator.setState(AssistantState.ERROR)
            }
        }
    }

    fun startStandardVoiceTurn() {
        val cfg = settings.value
        container.assistantCoordinator.setState(AssistantState.LISTENING)
        container.voiceEngine.startListening(
            language = cfg.language,
            onResult = { spoken ->
                sendChatMessage(spoken, speakReply = true)
            },
            onError = { err ->
                _deviceStatusMessage.value = err
                container.assistantCoordinator.setState(AssistantState.ERROR)
            }
        )
    }

    fun stopVoiceTurn() {
        container.voiceEngine.stopListening()
        container.voiceEngine.stopSpeaking()
        container.assistantCoordinator.setState(AssistantState.IDLE)
    }

    fun toggleGeminiLive() {
        viewModelScope.launch {
            if (liveConnectionState.value is LiveConnectionState.Active || liveConnectionState.value is LiveConnectionState.Connecting) {
                container.geminiLiveManager.stopLiveConversation()
                container.assistantCoordinator.setState(AssistantState.IDLE)
            } else {
                container.assistantCoordinator.setState(AssistantState.LISTENING)
                container.geminiLiveManager.startLiveConversation(settings.value)
            }
        }
    }

    fun setBackgroundMode(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setBackgroundModeEnabled(enabled)
            container.preferences.setWakeWordEnabled(enabled)
            val ctx = getApplication<Application>()
            if (enabled) {
                if (container.permissionManager.snapshot().microphoneGranted) {
                    ZorvexBackgroundService.start(ctx)
                } else {
                    _deviceStatusMessage.value = "Grant Microphone permission before enabling Background Wake-Word Mode."
                    container.preferences.setBackgroundModeEnabled(false)
                    container.preferences.setWakeWordEnabled(false)
                }
            } else {
                ZorvexBackgroundService.stop(ctx)
            }
        }
    }

    fun toggleMicMute() {
        viewModelScope.launch {
            val next = !settings.value.micMuted
            container.preferences.setMicMuted(next)
            container.wakeWordEngine.setMuted(next)
        }
    }

    fun launchFloatingAssistant() {
        val ctx = getApplication<Application>()
        container.assistantCoordinator.openFloatingAssistant()
        if (container.permissionManager.snapshot().overlayGranted) {
            val intent = Intent(ctx, ZorvexFloatingOverlayService::class.java)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }

    fun closeFloatingAssistant() {
        val ctx = getApplication<Application>()
        container.assistantCoordinator.closeFloatingAssistant()
        ctx.stopService(Intent(ctx, ZorvexFloatingOverlayService::class.java))
    }

    // Device Control Actions
    fun toggleFlashlight() {
        val target = !container.deviceControlEngine.isFlashlightOn
        val res = container.deviceControlEngine.setFlashlight(target)
        _flashlightOn.value = container.deviceControlEngine.isFlashlightOn
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun setStreamVolume(stream: String, percent: Int) {
        val res = container.deviceControlEngine.setStreamVolumePercent(stream, percent)
        _volumes.value = container.deviceControlEngine.readVolumes()
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun setBrightness(percent: Int) {
        val res = container.deviceControlEngine.setBrightnessPercent(percent)
        _brightnessPercent.value = container.deviceControlEngine.readBrightnessPercent()
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun toggleDnd(enable: Boolean) {
        val res = container.deviceControlEngine.setDoNotDisturb(enable)
        _dndEnabled.value = container.deviceControlEngine.isDndEnabled()
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun fetchCurrentLocation() {
        viewModelScope.launch {
            val res = container.deviceControlEngine.readCurrentLocation()
            _locationStatus.value = res.getOrElse { it.message ?: "Location unavailable" }
        }
    }

    fun launchApp(appNameOrPackage: String) {
        val res = container.deviceControlEngine.launchAppByNameOrPackage(appNameOrPackage)
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun createAlarm(hour: Int, minute: Int, label: String) {
        val res = container.deviceControlEngine.createSystemAlarm(hour, minute, label)
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun scheduleReminder(title: String, delayMinutes: Long) {
        val res = container.deviceControlEngine.scheduleReminder(title, delayMinutes)
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun requestDialerWithConfirmation(number: String) {
        if (number.isBlank()) return
        if (settings.value.confirmSensitiveActions) {
            container.assistantCoordinator.postConfirmation(
                PendingConfirmation(
                    id = "dial_$number",
                    title = "Confirm Phone Dialer",
                    description = "Open phone dialer for $number? You will still press call inside the dialer.",
                    actionName = "prepare_call",
                    parametersSummary = "Dial: $number",
                    onConfirm = { container.deviceControlEngine.openDialer(number).getOrElse { it.message ?: "Error" } }
                )
            )
        } else {
            _deviceStatusMessage.value = container.deviceControlEngine.openDialer(number).getOrElse { it.message }
        }
    }

    fun requestSmsWithConfirmation(number: String, body: String) {
        if (number.isBlank()) return
        if (settings.value.confirmSensitiveActions) {
            container.assistantCoordinator.postConfirmation(
                PendingConfirmation(
                    id = "sms_$number",
                    title = "Confirm SMS Draft",
                    description = "Open SMS composer with a draft for $number?",
                    actionName = "prepare_sms",
                    parametersSummary = "To: $number\nMessage: $body",
                    onConfirm = { container.deviceControlEngine.openSmsComposer(number, body).getOrElse { it.message ?: "Error" } }
                )
            )
        } else {
            _deviceStatusMessage.value = container.deviceControlEngine.openSmsComposer(number, body).getOrElse { it.message }
        }
    }

    fun clearStatusMessage() {
        _deviceStatusMessage.value = null
    }

    // Automation actions
    fun saveRoutine(
        id: Long = 0,
        name: String,
        description: String,
        triggerType: String,
        triggerValue: String,
        steps: List<RoutineStep>
    ) {
        viewModelScope.launch {
            container.automationEngine.saveRoutine(id, name, description, triggerType, triggerValue, steps)
        }
    }

    fun toggleRoutine(routine: AutomationRoutineEntity, enabled: Boolean) {
        viewModelScope.launch {
            container.automationEngine.setRoutineEnabled(routine, enabled)
        }
    }

    fun runRoutine(routine: AutomationRoutineEntity) {
        viewModelScope.launch {
            val res = container.automationEngine.executeRoutine(routine)
            _deviceStatusMessage.value = res.getOrElse { it.message }
            refreshTelemetry()
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            container.automationEngine.deleteRoutine(id)
        }
    }

    fun clearRoutineLogs() {
        viewModelScope.launch {
            container.automationEngine.clearLogs()
        }
    }

    fun openLocationSettings() {
        container.deviceControlEngine.openLocationSettings()
    }

    fun launchSystemCamera() {
        val res = container.deviceControlEngine.launchSystemCamera()
        _deviceStatusMessage.value = res.getOrElse { it.message }
    }

    fun shareText(text: String) {
        if (text.isBlank()) return
        com.example.core.FileShareHelper.shareText(getApplication(), text, "ZORVEX Share")
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val deletedBytes = ctx.cacheDir?.walkBottomUp()?.filter { it.isFile }?.sumOf {
                val len = it.length()
                if (it.delete()) len else 0L
            } ?: 0L
            val mb = deletedBytes / (1024f * 1024f)
            _deviceStatusMessage.value = "Cleared %.2f MB of temporary cache.".format(mb)
            refreshTelemetry()
        }
    }

    // Settings & Profile mutations
    fun setLanguage(lang: SupportedLanguage) = viewModelScope.launch { container.preferences.setLanguage(lang) }
    fun setPersonality(p: AiPersonality) = viewModelScope.launch { container.preferences.setPersonality(p) }
    fun setVoiceName(v: String) = viewModelScope.launch { container.preferences.setVoiceName(v) }
    fun setVoiceSpeed(s: Float) = viewModelScope.launch { container.preferences.setVoiceSpeed(s) }
    fun setSilentBackground(b: Boolean) = viewModelScope.launch { container.preferences.setSilentBackgroundMode(b) }
    fun setFloatingEnabled(b: Boolean) = viewModelScope.launch { container.preferences.setFloatingAssistantEnabled(b) }
    fun setUseGeminiLive(b: Boolean) = viewModelScope.launch { container.preferences.setUseGeminiLive(b) }
    fun setDarkTheme(b: Boolean) = viewModelScope.launch { container.preferences.setDarkThemeEnabled(b) }
    fun setMemoryEnabled(b: Boolean) = viewModelScope.launch { container.preferences.setMemoryEnabled(b) }
    fun setTemporaryChat(b: Boolean) = viewModelScope.launch { container.preferences.setTemporaryChatMode(b) }
    fun setConfirmSensitive(b: Boolean) = viewModelScope.launch { container.preferences.setConfirmSensitiveActions(b) }
    fun setSpeakNotifications(b: Boolean) = viewModelScope.launch { container.preferences.setSpeakNotificationsAloud(b) }
    fun setOnboardingCompleted(b: Boolean) = viewModelScope.launch { container.preferences.setOnboardingCompleted(b) }
    fun setRgbEdgeLighting(b: Boolean) = viewModelScope.launch { container.preferences.setRgbEdgeLightingEnabled(b) }
    fun setVoiceResponseEnabled(b: Boolean) = viewModelScope.launch { container.preferences.setVoiceResponseEnabled(b) }
    fun setNotificationSoundEnabled(b: Boolean) = viewModelScope.launch { container.preferences.setNotificationSoundEnabled(b) }
    fun setYoutubePluginEnabled(b: Boolean) = viewModelScope.launch { container.preferences.setYoutubePluginEnabled(b) }
    fun setYoutubeConfirmLaunch(b: Boolean) = viewModelScope.launch { container.preferences.setYoutubeConfirmLaunch(b) }
    fun setEditorExportDefaults(res: String, fps: Int, fmt: String) =
        viewModelScope.launch { container.preferences.setEditorExportDefaults(res, fps, fmt) }
    fun updateProfile(name: String, role: String, instructions: String) =
        viewModelScope.launch { container.preferences.updateProfile(name, role, instructions) }
}
