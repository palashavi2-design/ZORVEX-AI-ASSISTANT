package com.example.automation

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.RoutineScheduleWorker
import com.example.data.local.AutomationDao
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.RoutineLogEntity
import com.example.devicecontrol.DeviceControlEngine
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class RoutineStep(
    val type: String, // "DND", "FLASHLIGHT", "VOLUME_MEDIA", "LAUNCH_APP", "BATTERY_REPORT", "REMINDER"
    val value: String
)

class AutomationEngine(
    private val context: Context,
    private val automationDao: AutomationDao,
    private val deviceControlEngine: DeviceControlEngine
) {
    val routinesFlow: Flow<List<AutomationRoutineEntity>> = automationDao.observeRoutines()
    val logsFlow: Flow<List<RoutineLogEntity>> = automationDao.observeLogs()

    suspend fun seedDefaultRoutinesIfNeeded() {
        if (automationDao.getAllRoutinesSnapshot().isNotEmpty()) return
        val studySteps = JSONArray()
            .put(JSONObject().put("type", "DND").put("value", "on"))
            .put(JSONObject().put("type", "VOLUME_MEDIA").put("value", "25"))
            .put(JSONObject().put("type", "REMINDER").put("value", "25|Study Session Complete"))
            .toString()

        val batterySteps = JSONArray()
            .put(JSONObject().put("type", "BATTERY_REPORT").put("value", "full"))
            .toString()

        val nightSteps = JSONArray()
            .put(JSONObject().put("type", "DND").put("value", "on"))
            .put(JSONObject().put("type", "BRIGHTNESS").put("value", "15"))
            .toString()

        automationDao.upsertRoutine(
            AutomationRoutineEntity(
                name = "Study Mode",
                description = "Enables permitted DND, lowers media volume, and starts a 25-min study timer.",
                triggerType = "VOICE",
                triggerValue = "start study mode",
                actionsJson = studySteps,
                isEnabled = true
            )
        )
        automationDao.upsertRoutine(
            AutomationRoutineEntity(
                name = "Battery Telemetry",
                description = "Reports verified battery percentage, charging source, and thermal health.",
                triggerType = "VOICE",
                triggerValue = "battery status",
                actionsJson = batterySteps,
                isEnabled = true
            )
        )
        automationDao.upsertRoutine(
            AutomationRoutineEntity(
                name = "Night Shield",
                description = "Scheduled low-distraction focus profile at 22:30.",
                triggerType = "TIME",
                triggerValue = "22:30",
                actionsJson = nightSteps,
                isEnabled = false
            )
        )
    }

    suspend fun saveRoutine(
        id: Long = 0,
        name: String,
        description: String,
        triggerType: String,
        triggerValue: String,
        steps: List<RoutineStep>,
        enabled: Boolean = true
    ): Long {
        val arr = JSONArray()
        steps.forEach { step ->
            arr.put(JSONObject().put("type", step.type).put("value", step.value))
        }
        val routine = AutomationRoutineEntity(
            id = id,
            name = name.trim(),
            description = description.trim(),
            triggerType = triggerType,
            triggerValue = triggerValue.trim(),
            actionsJson = arr.toString(),
            isEnabled = enabled
        )
        val savedId = automationDao.upsertRoutine(routine)
        if (triggerType == "TIME" && enabled) {
            scheduleTimeRoutine(savedId, triggerValue)
        }
        return savedId
    }

    suspend fun setRoutineEnabled(routine: AutomationRoutineEntity, enabled: Boolean) {
        automationDao.setRoutineEnabled(routine.id, enabled)
        if (routine.triggerType == "TIME") {
            if (enabled) {
                scheduleTimeRoutine(routine.id, routine.triggerValue)
            } else {
                WorkManager.getInstance(context).cancelUniqueWork("routine_time_${routine.id}")
            }
        }
    }

    suspend fun deleteRoutine(id: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("routine_time_$id")
        automationDao.deleteRoutine(id)
    }

    suspend fun clearLogs() = automationDao.clearLogs()

    fun parseSteps(actionsJson: String): List<RoutineStep> {
        return try {
            val arr = JSONArray(actionsJson)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                RoutineStep(
                    type = obj.optString("type", "BATTERY_REPORT"),
                    value = obj.optString("value", "")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun tryMatchVoiceRoutine(spokenText: String): String? {
        val lower = spokenText.lowercase()
        val match = automationDao.getEnabledRoutines().firstOrNull { routine ->
            val trigger = routine.triggerValue.lowercase()
            trigger.isNotBlank() && (lower.contains(trigger) || lower.contains(routine.name.lowercase()))
        } ?: return null
        return executeRoutine(match).getOrElse { "Routine '${match.name}' encountered an error: ${it.message}" }
    }

    suspend fun executeRoutine(routine: AutomationRoutineEntity): Result<String> {
        val steps = parseSteps(routine.actionsJson)
        if (steps.isEmpty()) {
            automationDao.insertLog(
                RoutineLogEntity(
                    routineId = routine.id,
                    routineName = routine.name,
                    status = "ERROR",
                    details = "No executable steps configured."
                )
            )
            return Result.failure(IllegalStateException("Routine has no steps."))
        }

        val outcomes = mutableListOf<String>()
        var failures = 0

        for (step in steps) {
            val res = when (step.type) {
                "DND" -> deviceControlEngine.setDoNotDisturb(step.value.equals("on", ignoreCase = true))
                "FLASHLIGHT" -> deviceControlEngine.setFlashlight(step.value.equals("on", ignoreCase = true))
                "VOLUME_MEDIA" -> deviceControlEngine.setStreamVolumePercent("media", step.value.toIntOrNull() ?: 40)
                "BRIGHTNESS" -> deviceControlEngine.setBrightnessPercent(step.value.toIntOrNull() ?: 50)
                "LAUNCH_APP" -> deviceControlEngine.launchAppByNameOrPackage(step.value)
                "REMINDER" -> {
                    val parts = step.value.split("|", limit = 2)
                    val mins = parts.getOrNull(0)?.toLongOrNull() ?: 25L
                    val msg = parts.getOrNull(1) ?: routine.name
                    deviceControlEngine.scheduleReminder(msg, mins)
                }
                "BATTERY_REPORT" -> {
                    val bat = deviceControlEngine.readBatteryTelemetry()
                    Result.success("Battery is ${bat.percentage}% (${bat.chargingSource}, health: ${bat.healthLabel}).")
                }
                else -> Result.failure(IllegalArgumentException("Unsupported step type: ${step.type}"))
            }
            if (res.isSuccess) {
                outcomes.add(res.getOrDefault("Done"))
            } else {
                failures++
                outcomes.add("Skipped (${res.exceptionOrNull()?.message})")
            }
        }

        val summary = outcomes.joinToString(" • ")
        val status = when {
            failures == 0 -> "SUCCESS"
            failures < steps.size -> "PARTIAL"
            else -> "ERROR"
        }
        automationDao.markRoutineRan(routine.id, System.currentTimeMillis())
        automationDao.insertLog(
            RoutineLogEntity(
                routineId = routine.id,
                routineName = routine.name,
                status = status,
                details = summary
            )
        )
        return Result.success(summary)
    }

    private fun scheduleTimeRoutine(routineId: Long, hhmm: String) {
        val parts = hhmm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val delayMs = (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        val request = PeriodicWorkRequestBuilder<RoutineScheduleWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putLong(RoutineScheduleWorker.KEY_ROUTINE_ID, routineId).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "routine_time_$routineId",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
