package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.automation.AutomationEngine
import com.example.core.AiPersonality
import com.example.core.PendingConfirmation
import com.example.core.SupportedLanguage
import com.example.data.local.SecurityAuditDao
import com.example.data.local.SecurityAuditEntity
import com.example.data.preferences.ZorvexPreferences
import com.example.data.preferences.ZorvexSettingsState
import com.example.devicecontrol.DeviceControlEngine
import com.example.memory.MemoryManager
import com.example.security.CommandAllowlist
import com.example.smarthome.SmartHomeEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

private const val TAG = "GeminiAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiChatOutcome(
    val text: String,
    val toolActions: List<String> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null
)

class GeminiAiEngine(
    private val preferences: ZorvexPreferences,
    private val deviceControlEngine: DeviceControlEngine,
    private val automationEngine: AutomationEngine,
    private val memoryManager: MemoryManager,
    private val smartHomeEngine: SmartHomeEngine,
    private val securityAuditDao: SecurityAuditDao
) {

    private val functionDeclarations: List<FunctionDeclaration> by lazy {
        listOf(
            FunctionDeclaration(
                name = "toggle_flashlight",
                description = "Turn the Android device flashlight ON or OFF.",
                parameters = mapOf(
                    "enable" to Schema.boolean(description = "true to turn on, false to turn off")
                )
            ),
            FunctionDeclaration(
                name = "get_battery_status",
                description = "Read current device battery percentage, charging source, and health.",
                parameters = emptyMap()
            ),
            FunctionDeclaration(
                name = "adjust_volume",
                description = "Set audio stream volume percentage (media, ring, alarm, or notification).",
                parameters = mapOf(
                    "stream" to Schema.string(description = "One of: media, ring, alarm, notification"),
                    "percent" to Schema.integer(description = "Target percentage 0 to 100")
                )
            ),
            FunctionDeclaration(
                name = "set_brightness",
                description = "Set screen brightness percentage (5 to 100) if WRITE_SETTINGS is granted.",
                parameters = mapOf(
                    "percent" to Schema.integer(description = "Target brightness 5 to 100")
                )
            ),
            FunctionDeclaration(
                name = "open_system_settings",
                description = "Open system settings for wifi, bluetooth, dnd, display, or battery.",
                parameters = mapOf(
                    "target" to Schema.string(description = "wifi, bluetooth, dnd, display, or battery")
                )
            ),
            FunctionDeclaration(
                name = "launch_app",
                description = "Launch an installed Android application by name.",
                parameters = mapOf(
                    "appName" to Schema.string(description = "Display name of the installed application")
                )
            ),
            FunctionDeclaration(
                name = "create_alarm_or_reminder",
                description = "Create an alarm at hour:minute or schedule a delayed reminder notification.",
                parameters = mapOf(
                    "mode" to Schema.string(description = "alarm or reminder"),
                    "label" to Schema.string(description = "Alarm or reminder title"),
                    "hour" to Schema.integer(description = "Hour 0-23 for alarm", nullable = true),
                    "minute" to Schema.integer(description = "Minute 0-59 for alarm", nullable = true),
                    "delayMinutes" to Schema.integer(description = "Minutes from now for reminder", nullable = true)
                ),
                optionalParameters = listOf("hour", "minute", "delayMinutes")
            ),
            FunctionDeclaration(
                name = "toggle_dnd",
                description = "Enable or disable Do Not Disturb mode when Notification Policy Access is granted.",
                parameters = mapOf(
                    "enable" to Schema.boolean(description = "true to enable DND, false to disable")
                )
            ),
            FunctionDeclaration(
                name = "prepare_call",
                description = "Open the phone dialer for a phone number after user confirmation.",
                parameters = mapOf(
                    "phoneNumber" to Schema.string(description = "Phone number to dial")
                )
            ),
            FunctionDeclaration(
                name = "prepare_sms",
                description = "Prepare an SMS message in the messaging app after user confirmation.",
                parameters = mapOf(
                    "phoneNumber" to Schema.string(description = "Recipient phone number"),
                    "message" to Schema.string(description = "Draft SMS body")
                )
            ),
            FunctionDeclaration(
                name = "run_routine",
                description = "Execute a saved ZORVEX automation routine by name or trigger phrase.",
                parameters = mapOf(
                    "routineQuery" to Schema.string(description = "Name or trigger phrase of the routine")
                )
            ),
            FunctionDeclaration(
                name = "save_memory",
                description = "Save a user-approved preference, instruction, or note to AI Memory.",
                parameters = mapOf(
                    "category" to Schema.string(description = "PREFERENCE, INSTRUCTION, or NOTE"),
                    "title" to Schema.string(description = "Short title"),
                    "content" to Schema.string(description = "Memory detail")
                )
            )
        )
    }

    private fun buildSystemInstruction(settings: ZorvexSettingsState, memoryBlock: String): Content {
        val sb = StringBuilder()
        sb.appendLine(settings.personality.systemDirective)
        sb.appendLine(settings.language.promptDirective)
        sb.appendLine("User profile: Name='${settings.userName}', Role='${settings.userRole}'.")
        if (settings.customInstructions.isNotBlank()) {
            sb.appendLine("User custom instructions: ${settings.customInstructions}")
        }
        if (settings.memoryEnabled && memoryBlock.isNotBlank()) {
            sb.appendLine(memoryBlock)
        }
        sb.appendLine(
            "Security rule: Never claim a device action succeeded unless a tool response confirmed it. " +
                "Never invent hardware status. For calls, SMS, DND, or smart home changes, respect confirmation status."
        )
        return content { text(sb.toString()) }
    }

    private fun createGenerativeModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        withTools: Boolean = true
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstruction,
            tools = if (withTools) listOf(Tool.functionDeclarations(functionDeclarations)) else emptyList()
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun chatWithTools(
        userPrompt: String,
        history: List<Content>,
        settings: ZorvexSettingsState,
        onStreamingText: (String) -> Unit
    ): AiChatOutcome {
        val memoryBlock = if (settings.memoryEnabled) memoryManager.buildPromptContextBlock() else ""
        val sysInstruction = buildSystemInstruction(settings, memoryBlock)
        val primary by lazy { createGenerativeModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction, withTools = true) }
        val fallback by lazy { createGenerativeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction, withTools = true) }

        preferences.incrementAiRequestCount()

        val toolActions = mutableListOf<String>()
        var pendingConfirmation: PendingConfirmation? = null

        val reply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val streamBuffer = StringBuilder()
            var responseCalls = emptyList<FunctionCallPart>()

            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    streamBuffer.append(delta)
                    onStreamingText(streamBuffer.toString())
                }
                if (chunk.functionCalls.isNotEmpty()) {
                    responseCalls = chunk.functionCalls
                }
            }

            if (responseCalls.isNotEmpty()) {
                val fnParts = mutableListOf<FunctionResponsePart>()
                for (call in responseCalls) {
                    val outcome = executeAllowlistedTool(call, settings.confirmSensitiveActions)
                    toolActions.add(outcome.summary)
                    if (outcome.pendingConfirmation != null) {
                        pendingConfirmation = outcome.pendingConfirmation
                    }
                    fnParts.add(
                        FunctionResponsePart(
                            call.name,
                            JsonObject(
                                mapOf(
                                    "status" to JsonPrimitive(if (outcome.success) "ok" else "blocked_or_failed"),
                                    "details" to JsonPrimitive(outcome.summary)
                                )
                            )
                        )
                    )
                }

                val followUpBuffer = StringBuilder()
                chat.sendMessageStream(content("user") { fnParts.forEach { part(it) } }).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        followUpBuffer.append(delta)
                        onStreamingText(followUpBuffer.toString())
                    }
                }
                followUpBuffer.toString().ifBlank { toolActions.joinToString("\n") }
            } else {
                streamBuffer.toString()
            }
        }

        return AiChatOutcome(
            text = reply.ifBlank { "Command processed." },
            toolActions = toolActions,
            pendingConfirmation = pendingConfirmation
        )
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        prompt: String,
        settings: ZorvexSettingsState,
        onStreamingText: (String) -> Unit
    ): String {
        val memoryBlock = if (settings.memoryEnabled) memoryManager.buildPromptContextBlock() else ""
        val sysInstruction = buildSystemInstruction(settings, memoryBlock)
        val primary by lazy { createGenerativeModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction, withTools = false) }
        val fallback by lazy { createGenerativeModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction, withTools = false) }

        preferences.incrementAiRequestCount()
        val multimodalPrompt = content {
            image(bitmap)
            text(prompt)
        }
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onStreamingText(buf.toString())
                }
            }
            buf.toString()
        }
    }

    suspend fun generateStructuredJson(
        prompt: String,
        schema: Schema,
        settings: ZorvexSettingsState
    ): String {
        val sysInstruction = buildSystemInstruction(settings, "")
        fun buildCfg(level: ThinkingLevel) = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
        val primary by lazy {
            Firebase.ai.generativeModel(
                modelName = PRIMARY_MODEL,
                generationConfig = buildCfg(ThinkingLevel.LOW),
                systemInstruction = sysInstruction
            )
        }
        val fallback by lazy {
            Firebase.ai.generativeModel(
                modelName = FALLBACK_MODEL,
                generationConfig = buildCfg(ThinkingLevel.MINIMAL),
                systemInstruction = sysInstruction
            )
        }

        preferences.incrementAiRequestCount()
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
    }

    private data class ToolExecResult(
        val success: Boolean,
        val summary: String,
        val pendingConfirmation: PendingConfirmation? = null
    )

    private suspend fun executeAllowlistedTool(
        call: FunctionCallPart,
        confirmSensitive: Boolean
    ): ToolExecResult {
        if (!CommandAllowlist.isAllowed(call.name)) {
            securityAuditDao.insertAudit(
                SecurityAuditEntity(
                    eventType = "BLOCKED_TOOL",
                    description = "Blocked unapproved AI tool call: ${call.name}",
                    riskLevel = "HIGH"
                )
            )
            return ToolExecResult(false, "Blocked: '${call.name}' is not in the allowlisted command registry.")
        }

        securityAuditDao.insertAudit(
            SecurityAuditEntity(
                eventType = "AI_TOOL_CALL",
                description = "Executed tool '${call.name}'",
                riskLevel = if (CommandAllowlist.requiresConfirmation(call.name, confirmSensitive)) "SENSITIVE" else "LOW"
            )
        )

        if (CommandAllowlist.requiresConfirmation(call.name, confirmSensitive)) {
            val confirmation = buildPendingConfirmation(call)
            if (confirmation != null) {
                return ToolExecResult(
                    success = true,
                    summary = "Confirmation requested from user before executing ${call.name}.",
                    pendingConfirmation = confirmation
                )
            }
        }

        return executeImmediateTool(call)
    }

    private fun buildPendingConfirmation(call: FunctionCallPart): PendingConfirmation? {
        return when (call.name) {
            "prepare_call" -> {
                val number = call.args["phoneNumber"]?.jsonPrimitive?.content.orEmpty()
                PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    title = "Confirm Phone Dialer",
                    description = "ZORVEX wants to open your phone dialer for $number. Nothing is called automatically.",
                    actionName = "prepare_call",
                    parametersSummary = "Number: $number",
                    onConfirm = { deviceControlEngine.openDialer(number).getOrElse { it.message ?: "Failed" } }
                )
            }
            "prepare_sms" -> {
                val number = call.args["phoneNumber"]?.jsonPrimitive?.content.orEmpty()
                val msg = call.args["message"]?.jsonPrimitive?.content.orEmpty()
                PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    title = "Confirm SMS Draft",
                    description = "ZORVEX wants to open your SMS app with a draft to $number.",
                    actionName = "prepare_sms",
                    parametersSummary = "To: $number\nDraft: $msg",
                    onConfirm = { deviceControlEngine.openSmsComposer(number, msg).getOrElse { it.message ?: "Failed" } }
                )
            }
            "toggle_dnd" -> {
                val enable = call.args["enable"]?.jsonPrimitive?.booleanOrNull ?: true
                PendingConfirmation(
                    id = UUID.randomUUID().toString(),
                    title = "Confirm Do Not Disturb Change",
                    description = "Allow ZORVEX to ${if (enable) "enable" else "disable"} Do Not Disturb mode?",
                    actionName = "toggle_dnd",
                    parametersSummary = "DND -> ${if (enable) "ON" else "OFF"}",
                    onConfirm = { deviceControlEngine.setDoNotDisturb(enable).getOrElse { it.message ?: "Failed" } }
                )
            }
            else -> null
        }
    }

    private suspend fun executeImmediateTool(call: FunctionCallPart): ToolExecResult {
        return when (call.name) {
            "toggle_flashlight" -> {
                val enable = call.args["enable"]?.jsonPrimitive?.booleanOrNull ?: true
                val res = deviceControlEngine.setFlashlight(enable)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Flashlight unavailable." })
            }
            "get_battery_status" -> {
                val bat = deviceControlEngine.readBatteryTelemetry()
                ToolExecResult(
                    true,
                    "Battery ${bat.percentage}%, source: ${bat.chargingSource}, health: ${bat.healthLabel}, temp: ${bat.temperatureCelsius}°C."
                )
            }
            "adjust_volume" -> {
                val stream = call.args["stream"]?.jsonPrimitive?.content ?: "media"
                val pct = call.args["percent"]?.jsonPrimitive?.intOrNull ?: 50
                val res = deviceControlEngine.setStreamVolumePercent(stream, pct)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Failed to adjust volume." })
            }
            "set_brightness" -> {
                val pct = call.args["percent"]?.jsonPrimitive?.intOrNull ?: 50
                val res = deviceControlEngine.setBrightnessPercent(pct)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Failed to adjust brightness." })
            }
            "open_system_settings" -> {
                val target = call.args["target"]?.jsonPrimitive?.content ?: "wifi"
                val res = deviceControlEngine.openSystemSettingsScreen(target)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Failed to open settings." })
            }
            "launch_app" -> {
                val name = call.args["appName"]?.jsonPrimitive?.content.orEmpty()
                val res = deviceControlEngine.launchAppByNameOrPackage(name)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "App not found." })
            }
            "create_alarm_or_reminder" -> {
                val mode = call.args["mode"]?.jsonPrimitive?.content ?: "reminder"
                val label = call.args["label"]?.jsonPrimitive?.content ?: "ZORVEX Task"
                val res = if (mode.equals("alarm", ignoreCase = true)) {
                    val h = call.args["hour"]?.jsonPrimitive?.intOrNull ?: 7
                    val m = call.args["minute"]?.jsonPrimitive?.intOrNull ?: 0
                    deviceControlEngine.createSystemAlarm(h, m, label)
                } else {
                    val mins = (call.args["delayMinutes"]?.jsonPrimitive?.intOrNull ?: 15).toLong()
                    deviceControlEngine.scheduleReminder(label, mins)
                }
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Failed to schedule." })
            }
            "toggle_dnd" -> {
                val enable = call.args["enable"]?.jsonPrimitive?.booleanOrNull ?: true
                val res = deviceControlEngine.setDoNotDisturb(enable)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "DND policy access required." })
            }
            "prepare_call" -> {
                val number = call.args["phoneNumber"]?.jsonPrimitive?.content.orEmpty()
                val res = deviceControlEngine.openDialer(number)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "Dialer failed." })
            }
            "prepare_sms" -> {
                val number = call.args["phoneNumber"]?.jsonPrimitive?.content.orEmpty()
                val msg = call.args["message"]?.jsonPrimitive?.content.orEmpty()
                val res = deviceControlEngine.openSmsComposer(number, msg)
                ToolExecResult(res.isSuccess, res.getOrElse { it.message ?: "SMS composer failed." })
            }
            "run_routine" -> {
                val query = call.args["routineQuery"]?.jsonPrimitive?.content.orEmpty()
                val matched = automationEngine.tryMatchVoiceRoutine(query)
                if (matched != null) {
                    ToolExecResult(true, matched)
                } else {
                    ToolExecResult(false, "No enabled routine matched '$query'.")
                }
            }
            "save_memory" -> {
                val cat = call.args["category"]?.jsonPrimitive?.content ?: "NOTE"
                val title = call.args["title"]?.jsonPrimitive?.content ?: "Assistant Note"
                val content = call.args["content"]?.jsonPrimitive?.content.orEmpty()
                memoryManager.saveMemory(category = cat, title = title, content = content)
                ToolExecResult(true, "Saved memory '$title' under $cat.")
            }
            else -> ToolExecResult(false, "Unsupported tool call.")
        }
    }
}
