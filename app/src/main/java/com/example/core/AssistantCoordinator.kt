package com.example.core

import android.util.Log
import com.example.ai.GeminiAiEngine
import com.example.automation.AutomationEngine
import com.example.data.preferences.ZorvexSettingsState
import com.example.voice.VoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AssistantCoordinator"

class AssistantCoordinator(
    private val geminiAiEngine: GeminiAiEngine,
    private val automationEngine: AutomationEngine,
    private val voiceEngine: VoiceEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _floatingVisible = MutableStateFlow(false)
    val floatingVisible: StateFlow<Boolean> = _floatingVisible.asStateFlow()

    private val _floatingTranscript = MutableStateFlow("")
    val floatingTranscript: StateFlow<String> = _floatingTranscript.asStateFlow()

    private val _floatingResponse = MutableStateFlow("")
    val floatingResponse: StateFlow<String> = _floatingResponse.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    fun openFloatingAssistant() {
        _floatingVisible.value = true
    }

    fun closeFloatingAssistant() {
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        _floatingVisible.value = false
        _assistantState.value = AssistantState.IDLE
    }

    fun setState(state: AssistantState) {
        _assistantState.value = state
    }

    fun postConfirmation(confirmation: PendingConfirmation?) {
        _pendingConfirmation.value = confirmation
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        scope.launch {
            val result = pending.onConfirm()
            _floatingResponse.value = result
        }
    }

    fun dismissPendingAction() {
        _pendingConfirmation.value?.onCancel?.invoke()
        _pendingConfirmation.value = null
    }

    fun onWakeWordTriggered(trailingCommand: String?, settings: ZorvexSettingsState) {
        _assistantState.value = AssistantState.WAKE_DETECTED
        if (settings.floatingAssistantEnabled) {
            _floatingVisible.value = true
        }
        if (!trailingCommand.isNullOrBlank()) {
            _floatingTranscript.value = trailingCommand
            processCommand(trailingCommand, settings, fromBackground = true)
        } else {
            _floatingResponse.value = "Listening for your command..."
            startVoiceCommand(settings, fromBackground = true)
        }
    }

    fun startVoiceCommand(settings: ZorvexSettingsState, fromBackground: Boolean = false) {
        if (settings.micMuted) {
            _assistantState.value = AssistantState.ERROR
            _floatingResponse.value = "Microphone is muted. Unmute to talk."
            return
        }
        _assistantState.value = AssistantState.LISTENING
        _floatingResponse.value = "Listening..."
        voiceEngine.startListening(
            language = settings.language,
            onResult = { spoken ->
                _floatingTranscript.value = spoken
                processCommand(spoken, settings, fromBackground = fromBackground)
            },
            onError = { err ->
                _assistantState.value = AssistantState.ERROR
                _floatingResponse.value = err
            }
        )
    }

    fun processCommand(
        command: String,
        settings: ZorvexSettingsState,
        fromBackground: Boolean = false
    ) {
        scope.launch {
            _assistantState.value = AssistantState.THINKING
            _floatingTranscript.value = command
            try {
                // First check voice-triggered smart automation routines
                val routineOutcome = automationEngine.tryMatchVoiceRoutine(command)
                val finalAnswer = if (routineOutcome != null) {
                    routineOutcome
                } else {
                    val aiOutcome = geminiAiEngine.chatWithTools(
                        userPrompt = command,
                        history = emptyList(),
                        settings = settings,
                        onStreamingText = { partial ->
                            _floatingResponse.value = partial
                        }
                    )
                    if (aiOutcome.pendingConfirmation != null) {
                        _pendingConfirmation.value = aiOutcome.pendingConfirmation
                    }
                    aiOutcome.text
                }

                _floatingResponse.value = finalAnswer
                val shouldSpeak = !(fromBackground && settings.silentBackgroundMode)
                if (shouldSpeak) {
                    _assistantState.value = AssistantState.SPEAKING
                    voiceEngine.speak(finalAnswer, settings.language, settings.voiceSpeed)
                    delay(1200L)
                }
                if (_assistantState.value != AssistantState.LISTENING) {
                    _assistantState.value = AssistantState.IDLE
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice command timed out", e)
                _assistantState.value = AssistantState.ERROR
                _floatingResponse.value = "Request timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice command failed", e)
                _assistantState.value = AssistantState.ERROR
                _floatingResponse.value = e.localizedMessage ?: "Unable to process command."
            }
        }
    }
}
