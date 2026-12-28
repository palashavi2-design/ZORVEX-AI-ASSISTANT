package com.example.wakeword

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "WakeWordEngine"

enum class WakeWordStatus(val label: String) {
    STOPPED("Stopped"),
    MUTED("Microphone Muted"),
    LISTENING_LOCAL("Listening Locally for 'Hey ZORVEX'"),
    WAKE_TRIGGERED("Wake Phrase Detected"),
    UNAVAILABLE("Fallback: Tap-to-Talk Mode")
}

class WakeWordEngine(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var muted = false
    private var onWakeDetectedCallback: ((String?) -> Unit)? = null

    private val _status = MutableStateFlow(WakeWordStatus.STOPPED)
    val status: StateFlow<WakeWordStatus> = _status.asStateFlow()

    private val _lastHeard = MutableStateFlow("")
    val lastHeard: StateFlow<String> = _lastHeard.asStateFlow()

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    fun isLocalRecognizerAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun start(onWakeDetected: (String?) -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _status.value = WakeWordStatus.UNAVAILABLE
            return
        }
        onWakeDetectedCallback = onWakeDetected
        active = true
        if (muted) {
            _status.value = WakeWordStatus.MUTED
            return
        }
        if (!isLocalRecognizerAvailable()) {
            _status.value = WakeWordStatus.UNAVAILABLE
            return
        }
        scheduleNextCycle(delayMs = 100L)
    }

    fun setMuted(isMuted: Boolean) {
        muted = isMuted
        if (isMuted) {
            mainHandler.post {
                recognizer?.cancel()
            }
            _micLevel.value = 0f
            if (active) _status.value = WakeWordStatus.MUTED
        } else if (active) {
            scheduleNextCycle(delayMs = 150L)
        }
    }

    fun stop() {
        active = false
        _micLevel.value = 0f
        _status.value = WakeWordStatus.STOPPED
        mainHandler.post {
            mainHandler.removeCallbacksAndMessages(null)
            try {
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
        }
    }

    private fun scheduleNextCycle(delayMs: Long) {
        if (!active || muted) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ listenOnceForWakePhrase() }, delayMs)
    }

    private fun listenOnceForWakePhrase() {
        if (!active || muted) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _status.value = WakeWordStatus.UNAVAILABLE
            return
        }
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _status.value = WakeWordStatus.LISTENING_LOCAL
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        _micLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _micLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _micLevel.value = 0f
                        if (active && !muted) {
                            // Battery-conscious backoff between cycles
                            val backoff = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 600L
                            scheduleNextCycle(backoff)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _micLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val best = matches.firstOrNull().orEmpty()
                        if (best.isNotBlank()) _lastHeard.value = best

                        val matched = matches.firstOrNull { containsWakePhrase(it) }
                        if (matched != null) {
                            val trailingCommand = extractTrailingCommand(matched)
                            _status.value = WakeWordStatus.WAKE_TRIGGERED
                            onWakeDetectedCallback?.invoke(trailingCommand)
                            // Pause briefly before resuming wake monitoring
                            scheduleNextCycle(3500L)
                        } else {
                            scheduleNextCycle(350L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (containsWakePhrase(partial)) {
                            _lastHeard.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Wake-word recognizer failed", e)
            _status.value = WakeWordStatus.UNAVAILABLE
        }
    }

    companion object {
        private val WAKE_PATTERNS = listOf(
            "hey zorvex",
            "hey zorvec",
            "hey zorvax",
            "a zorvex",
            "hi zorvex",
            "ok zorvex",
            "zorvex"
        )

        fun containsWakePhrase(transcript: String): Boolean {
            val normalized = transcript.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").trim()
            return WAKE_PATTERNS.any { normalized.contains(it) }
        }

        fun extractTrailingCommand(transcript: String): String? {
            val lower = transcript.lowercase()
            for (pattern in WAKE_PATTERNS) {
                val idx = lower.indexOf(pattern)
                if (idx >= 0) {
                    val rest = transcript.substring(idx + pattern.length).trim(' ', ',', '.', '!', '?')
                    if (rest.isNotBlank()) return rest
                }
            }
            return null
        }
    }
}
