package com.example.pccompanion

import android.content.Context
import android.net.Uri
import com.example.data.local.PcCompanionDao
import com.example.data.local.PcCompanionEntity
import com.example.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

enum class ApprovedPcCommand(val commandId: String, val label: String) {
    MEDIA_PLAY_PAUSE("media_play_pause", "Media Play / Pause"),
    MUTE_AUDIO("mute_audio", "Mute PC Audio"),
    LOCK_SCREEN("lock_screen", "Lock Windows Session"),
    GET_SYSTEM_METRICS("get_metrics", "Refresh PC Telemetry")
}

class PcCompanionEngine(
    private val context: Context,
    private val companionDao: PcCompanionDao,
    private val cryptoManager: CryptoManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    val companionsFlow: Flow<List<PcCompanionEntity>> = companionDao.observeCompanions()

    fun generatePairingCode(): String {
        val rng = SecureRandom()
        val a = 1000 + rng.nextInt(9000)
        val b = 1000 + rng.nextInt(9000)
        return "ZVX-$a-$b"
    }

    suspend fun pairCompanion(
        deviceName: String,
        hostAddress: String,
        port: Int,
        pairingCode: String,
        sharedSecret: String
    ): Result<PcCompanionEntity> = withContext(Dispatchers.IO) {
        val cleanHost = hostAddress.trim()
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("PC LAN IP or hostname is required."))
        }
        val safePort = port.coerceIn(1024, 65535)
        val secret = sharedSecret.ifBlank { pairingCode }
        val entity = PcCompanionEntity(
            deviceName = deviceName.ifBlank { "Windows Workstation" },
            hostAddress = cleanHost,
            port = safePort,
            pairingCode = pairingCode,
            encryptedSharedSecret = cryptoManager.encrypt(secret),
            isConnected = false,
            statusSummary = "Paired locally (verify connection)"
        )
        val id = companionDao.upsertCompanion(entity)
        val saved = entity.copy(id = id)
        // Attempt real handshake ping
        val pingResult = pingCompanion(saved)
        if (pingResult.isSuccess) {
            val updated = saved.copy(
                isConnected = true,
                statusSummary = pingResult.getOrDefault("Connected"),
                lastSeenAt = System.currentTimeMillis()
            )
            companionDao.upsertCompanion(updated)
            Result.success(updated)
        } else {
            Result.success(saved)
        }
    }

    suspend fun pingCompanion(companion: PcCompanionEntity): Result<String> = withContext(Dispatchers.IO) {
        val secret = cryptoManager.decrypt(companion.encryptedSharedSecret)
        val request = Request.Builder()
            .url("http://${companion.hostAddress}:${companion.port}/api/zorvex/status")
            .header("X-Zorvex-Token", secret)
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val offline = companion.copy(
                        isConnected = false,
                        statusSummary = "HTTP ${response.code} from companion"
                    )
                    companionDao.upsertCompanion(offline)
                    return@withContext Result.failure(IllegalStateException("Companion returned HTTP ${response.code}"))
                }
                val json = JSONObject(response.body?.string().orEmpty().ifBlank { "{}" })
                val summary = json.optString("summary", "Online & Verified")
                companionDao.upsertCompanion(
                    companion.copy(
                        isConnected = true,
                        statusSummary = summary,
                        lastSeenAt = System.currentTimeMillis()
                    )
                )
                Result.success(summary)
            }
        } catch (e: Exception) {
            companionDao.upsertCompanion(
                companion.copy(
                    isConnected = false,
                    statusSummary = "Unreachable (${e.javaClass.simpleName})"
                )
            )
            Result.failure(IllegalStateException("PC Companion unreachable at ${companion.hostAddress}:${companion.port}. Ensure the Windows companion listener is running on the same LAN."))
        }
    }

    suspend fun sendText(companion: PcCompanionEntity, text: String): Result<String> =
        postJson(companion, "/api/zorvex/text", JSONObject().put("text", text))

    suspend fun sendApprovedCommand(companion: PcCompanionEntity, command: ApprovedPcCommand): Result<String> =
        postJson(companion, "/api/zorvex/command", JSONObject().put("command", command.commandId))

    suspend fun sendSelectedFile(companion: PcCompanionEntity, uri: Uri, displayName: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))
                if (bytes.size > 15 * 1024 * 1024) {
                    return@withContext Result.failure(IllegalArgumentException("File exceeds 15 MB transfer limit."))
                }
                val encoded = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                val payload = JSONObject()
                    .put("fileName", displayName)
                    .put("base64Content", encoded)
                postJson(companion, "/api/zorvex/file", payload)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun postJson(companion: PcCompanionEntity, path: String, json: JSONObject): Result<String> =
        withContext(Dispatchers.IO) {
            val secret = cryptoManager.decrypt(companion.encryptedSharedSecret)
            val req = Request.Builder()
                .url("http://${companion.hostAddress}:${companion.port}$path")
                .header("X-Zorvex-Token", secret)
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Companion rejected request (HTTP ${resp.code})."))
                    }
                    Result.success("Delivered to ${companion.deviceName}.")
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Failed to reach ${companion.deviceName}: ${e.localizedMessage}"))
            }
        }

    suspend fun disconnect(id: Long) {
        companionDao.deleteCompanion(id)
    }

    suspend fun disconnectAll() {
        companionDao.clearAllCompanions()
    }
}
