package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.preferences.ZorvexSettingsState
import com.example.devicecontrol.DeviceControlEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val TAG = "GeminiLiveManager"
private const val LIVE_MODEL_NAME = "gemini-2.5-flash-native-audio-preview-12-2025"

sealed interface LiveConnectionState {
    data object Disconnected : LiveConnectionState
    data object Connecting : LiveConnectionState
    data object Active : LiveConnectionState
    data class Error(val message: String) : LiveConnectionState
}

@OptIn(PublicPreviewAPI::class)
class GeminiLiveManager(
    private val context: Context,
    private val deviceControlEngine: DeviceControlEngine
) {
    private var activeSession: LiveSession? = null

    private val _connectionState = MutableStateFlow<LiveConnectionState>(LiveConnectionState.Disconnected)
    val connectionState: StateFlow<LiveConnectionState> = _connectionState.asStateFlow()

    suspend fun startLiveConversation(settings: ZorvexSettingsState) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _connectionState.value = LiveConnectionState.Error("Microphone permission is required for Gemini Live voice.")
            return
        }
        _connectionState.value = LiveConnectionState.Connecting
        try {
            val batteryTool = FunctionDeclaration(
                name = "get_battery_status",
                description = "Get current device battery percentage and charging status",
                parameters = emptyMap()
            )
            val torchTool = FunctionDeclaration(
                name = "toggle_flashlight",
                description = "Turn device flashlight ON or OFF",
                parameters = mapOf("enable" to Schema.boolean("true for on, false for off"))
            )
            val voiceName = settings.voiceName.uppercase().ifBlank { "KORE" }
            val sysInstruction = content {
                text(
                    "${settings.personality.systemDirective} ${settings.language.promptDirective} " +
                        "Keep voice answers natural, direct, and concise."
                )
            }
            val liveModel = Firebase.ai.liveModel(
                modelName = LIVE_MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(voiceName))
                },
                tools = listOf(Tool.functionDeclarations(listOf(batteryTool, torchTool))),
                systemInstruction = sysInstruction
            )
            val session = liveModel.connect()
            activeSession = session
            session.startAudioConversation(::handleLiveFunctionCall)
            _connectionState.value = LiveConnectionState.Active
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Live connection failed", e)
            _connectionState.value = LiveConnectionState.Error(
                e.localizedMessage ?: "Gemini Live API unavailable right now. Standard Voice mode remains active."
            )
        }
    }

    private fun handleLiveFunctionCall(call: FunctionCallPart): FunctionResponsePart {
        return when (call.name) {
            "get_battery_status" -> {
                val bat = deviceControlEngine.readBatteryTelemetry()
                FunctionResponsePart(
                    call.name,
                    JsonObject(
                        mapOf(
                            "percentage" to JsonPrimitive(bat.percentage),
                            "charging" to JsonPrimitive(bat.isCharging),
                            "source" to JsonPrimitive(bat.chargingSource)
                        )
                    )
                )
            }
            "toggle_flashlight" -> {
                val enable = call.args["enable"]?.jsonPrimitive?.booleanOrNull ?: true
                val res = deviceControlEngine.setFlashlight(enable)
                FunctionResponsePart(
                    call.name,
                    JsonObject(
                        mapOf(
                            "success" to JsonPrimitive(res.isSuccess),
                            "message" to JsonPrimitive(res.getOrElse { it.message ?: "Unavailable" })
                        )
                    )
                )
            }
            else -> FunctionResponsePart(
                call.name,
                JsonObject(mapOf("error" to JsonPrimitive("Unrecognized tool")))
            )
        }
    }

    suspend fun stopLiveConversation() {
        try {
            activeSession?.stopAudioConversation()
            activeSession?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing LiveSession", e)
        } finally {
            activeSession = null
            _connectionState.value = LiveConnectionState.Disconnected
        }
    }
}
