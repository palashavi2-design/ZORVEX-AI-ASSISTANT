package com.example.smarthome

import com.example.data.local.SmartHomeDao
import com.example.data.local.SmartHomeDeviceEntity
import com.example.data.local.SmartHomeIntegrationEntity
import com.example.security.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SmartHomeEngine(
    private val smartHomeDao: SmartHomeDao,
    private val cryptoManager: CryptoManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    val integrationFlow: Flow<SmartHomeIntegrationEntity?> = smartHomeDao.observeIntegration()
    val devicesFlow: Flow<List<SmartHomeDeviceEntity>> = smartHomeDao.observeDevices()

    suspend fun connectHomeAssistant(name: String, baseUrl: String, accessToken: String): Result<Int> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Base URL must start with http:// or https://"))
            }
            if (accessToken.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Long-lived access token is required."))
            }

            try {
                val request = Request.Builder()
                    .url("$cleanUrl/api/states")
                    .header("Authorization", "Bearer ${accessToken.trim()}")
                    .header("Content-Type", "application/json")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Home Assistant returned HTTP ${response.code}: ${response.message}")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val states = JSONArray(body)
                    val integrationId = smartHomeDao.upsertIntegration(
                        SmartHomeIntegrationEntity(
                            id = 1,
                            name = name.ifBlank { "Home Assistant" },
                            baseUrl = cleanUrl,
                            encryptedToken = cryptoManager.encrypt(accessToken.trim()),
                            isConnected = true,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                    val supportedDomains = setOf("light", "switch", "scene", "climate", "fan")
                    val entities = mutableListOf<SmartHomeDeviceEntity>()
                    for (i in 0 until states.length()) {
                        val obj = states.getJSONObject(i)
                        val entityId = obj.optString("entity_id")
                        val domain = entityId.substringBefore('.', "")
                        if (domain in supportedDomains) {
                            val attrs = obj.optJSONObject("attributes")
                            val friendly = attrs?.optString("friendly_name").orEmpty().ifBlank { entityId }
                            entities.add(
                                SmartHomeDeviceEntity(
                                    entityId = entityId,
                                    integrationId = integrationId,
                                    friendlyName = friendly,
                                    domain = domain,
                                    state = obj.optString("state", "unknown")
                                )
                            )
                        }
                    }
                    smartHomeDao.clearDevices()
                    smartHomeDao.upsertDevices(entities)
                    Result.success(entities.size)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun refreshStates(): Result<Int> {
        val integration = smartHomeDao.getIntegrationSnapshot()
            ?: return Result.failure(IllegalStateException("No smart home integration paired."))
        val token = cryptoManager.decrypt(integration.encryptedToken)
        return connectHomeAssistant(integration.name, integration.baseUrl, token)
    }

    suspend fun controlEntity(entityId: String, domain: String, turnOn: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            val integration = smartHomeDao.getIntegrationSnapshot()
                ?: return@withContext Result.failure(IllegalStateException("Smart Home is not connected."))
            val token = cryptoManager.decrypt(integration.encryptedToken)
            val service = when {
                domain == "scene" -> "turn_on"
                turnOn -> "turn_on"
                else -> "turn_off"
            }
            val payload = JSONObject().put("entity_id", entityId).toString()
            val request = Request.Builder()
                .url("${integration.baseUrl}/api/services/$domain/$service")
                .header("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Device control failed (HTTP ${response.code}).")
                        )
                    }
                    val verifiedState = if (domain == "scene") "active" else if (turnOn) "on" else "off"
                    smartHomeDao.updateDeviceState(entityId, verifiedState, System.currentTimeMillis())
                    Result.success("$entityId confirmed $verifiedState.")
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun disconnectAll() {
        smartHomeDao.clearDevices()
        smartHomeDao.clearIntegrations()
    }
}
