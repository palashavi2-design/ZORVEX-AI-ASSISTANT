package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val languageCode: String = "en",
    val isTemporary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val role: String, // "user", "model", "system_tool"
    val content: String,
    val toolActionLabel: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_routines")
data class AutomationRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val triggerType: String, // "VOICE", "TIME", "MANUAL"
    val triggerValue: String, // e.g. "start study mode" or "22:00"
    val actionsJson: String, // JSON array of steps: [{"type":"DND","value":"on"}, ...]
    val isEnabled: Boolean = true,
    val lastRunAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routine_logs")
data class RoutineLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val routineName: String,
    val status: String, // "SUCCESS", "PARTIAL", "ERROR"
    val details: String,
    val executedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "document_records")
data class DocumentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mimeType: String,
    val uriString: String,
    val extractedText: String,
    val summary: String,
    val keyPoints: String,
    val pageCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_records")
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val body: String,
    val priority: String, // "HIGH", "NORMAL", "LOW"
    val isRedacted: Boolean = false,
    val postedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_items")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "PREFERENCE", "INSTRUCTION", "NOTE"
    val title: String,
    val encryptedContent: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_home_integrations")
data class SmartHomeIntegrationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val encryptedToken: String,
    val isConnected: Boolean = false,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_home_devices")
data class SmartHomeDeviceEntity(
    @PrimaryKey val entityId: String,
    val integrationId: Long,
    val friendlyName: String,
    val domain: String, // "light", "switch", "scene", "climate", "sensor"
    val state: String,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "pc_companions")
data class PcCompanionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceName: String,
    val hostAddress: String,
    val port: Int = 8742,
    val pairingCode: String,
    val encryptedSharedSecret: String,
    val isConnected: Boolean = false,
    val statusSummary: String = "Paired - Ready",
    val lastSeenAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_audits")
data class SecurityAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String,
    val description: String,
    val riskLevel: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "creative_assets")
data class CreativeAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetType: String, // "IMAGE", "VIDEO", "STORYBOARD", "THUMBNAIL"
    val mode: String, // "Text-to-Image", "Text-to-Video", etc.
    val style: String,
    val aspectRatio: String,
    val prompt: String,
    val durationSeconds: Int = 0,
    val filePath: String = "",
    val metadataJson: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "editor_projects")
data class EditorProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val projectJson: String,
    val exportedPath: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tool_history")
data class ToolHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolType: String, // "CODE", "PDF", "QR", "TRANSLATOR", "MATH", "STUDY"
    val title: String,
    val inputSummary: String,
    val outputContent: String,
    val extraJson: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

