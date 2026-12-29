package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_sessions WHERE isTemporary = 0 ORDER BY updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET updatedAt = :updatedAt, title = :title WHERE id = :id")
    suspend fun updateSession(id: Long, title: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM chat_sessions")
    suspend fun clearAllSessions()
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automation_routines ORDER BY createdAt DESC")
    fun observeRoutines(): Flow<List<AutomationRoutineEntity>>

    @Query("SELECT * FROM automation_routines WHERE isEnabled = 1")
    suspend fun getEnabledRoutines(): List<AutomationRoutineEntity>

    @Query("SELECT * FROM automation_routines")
    suspend fun getAllRoutinesSnapshot(): List<AutomationRoutineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: AutomationRoutineEntity): Long

    @Query("UPDATE automation_routines SET isEnabled = :enabled WHERE id = :id")
    suspend fun setRoutineEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE automation_routines SET lastRunAt = :timestamp WHERE id = :id")
    suspend fun markRoutineRan(id: Long, timestamp: Long)

    @Query("DELETE FROM automation_routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Query("SELECT * FROM routine_logs ORDER BY executedAt DESC LIMIT 100")
    fun observeLogs(): Flow<List<RoutineLogEntity>>

    @Insert
    suspend fun insertLog(log: RoutineLogEntity)

    @Query("DELETE FROM routine_logs")
    suspend fun clearLogs()
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM document_records ORDER BY createdAt DESC")
    fun observeDocuments(): Flow<List<DocumentRecordEntity>>

    @Query("SELECT * FROM document_records WHERE id = :id")
    suspend fun getDocumentById(id: Long): DocumentRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: DocumentRecordEntity): Long

    @Update
    suspend fun updateDocument(doc: DocumentRecordEntity)

    @Query("DELETE FROM document_records WHERE id = :id")
    suspend fun deleteDocument(id: Long)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notification_records ORDER BY postedAt DESC LIMIT 200")
    fun observeNotifications(): Flow<List<NotificationRecordEntity>>

    @Query("SELECT * FROM notification_records ORDER BY postedAt DESC LIMIT 50")
    suspend fun getRecentNotifications(): List<NotificationRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(record: NotificationRecordEntity)

    @Query("DELETE FROM notification_records")
    suspend fun clearAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memory_items ORDER BY updatedAt DESC")
    suspend fun getAllMemoriesSnapshot(): List<MemoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(item: MemoryItemEntity): Long

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM memory_items")
    suspend fun clearAllMemories()
}

@Dao
interface SmartHomeDao {
    @Query("SELECT * FROM smart_home_integrations ORDER BY lastSyncedAt DESC LIMIT 1")
    fun observeIntegration(): Flow<SmartHomeIntegrationEntity?>

    @Query("SELECT * FROM smart_home_integrations LIMIT 1")
    suspend fun getIntegrationSnapshot(): SmartHomeIntegrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIntegration(integration: SmartHomeIntegrationEntity): Long

    @Query("DELETE FROM smart_home_integrations")
    suspend fun clearIntegrations()

    @Query("SELECT * FROM smart_home_devices ORDER BY domain, friendlyName")
    fun observeDevices(): Flow<List<SmartHomeDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevices(devices: List<SmartHomeDeviceEntity>)

    @Query("UPDATE smart_home_devices SET state = :state, lastUpdated = :updatedAt WHERE entityId = :entityId")
    suspend fun updateDeviceState(entityId: String, state: String, updatedAt: Long)

    @Query("DELETE FROM smart_home_devices")
    suspend fun clearDevices()
}

@Dao
interface PcCompanionDao {
    @Query("SELECT * FROM pc_companions ORDER BY lastSeenAt DESC")
    fun observeCompanions(): Flow<List<PcCompanionEntity>>

    @Query("SELECT * FROM pc_companions ORDER BY lastSeenAt DESC LIMIT 1")
    suspend fun getPrimaryCompanion(): PcCompanionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompanion(companion: PcCompanionEntity): Long

    @Query("DELETE FROM pc_companions WHERE id = :id")
    suspend fun deleteCompanion(id: Long)

    @Query("DELETE FROM pc_companions")
    suspend fun clearAllCompanions()
}

@Dao
interface SecurityAuditDao {
    @Query("SELECT * FROM security_audits ORDER BY timestamp DESC LIMIT 100")
    fun observeAudits(): Flow<List<SecurityAuditEntity>>

    @Insert
    suspend fun insertAudit(audit: SecurityAuditEntity)

    @Query("DELETE FROM security_audits")
    suspend fun clearAudits()
}

@Dao
interface CreativeAssetDao {
    @Query("SELECT * FROM creative_assets ORDER BY createdAt DESC LIMIT 100")
    fun observeAssets(): Flow<List<CreativeAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: CreativeAssetEntity): Long

    @Query("DELETE FROM creative_assets WHERE id = :id")
    suspend fun deleteAsset(id: Long)

    @Query("DELETE FROM creative_assets")
    suspend fun clearAll()
}

@Dao
interface EditorProjectDao {
    @Query("SELECT * FROM editor_projects ORDER BY updatedAt DESC LIMIT 50")
    fun observeProjects(): Flow<List<EditorProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: EditorProjectEntity): Long

    @Query("DELETE FROM editor_projects WHERE id = :id")
    suspend fun deleteProject(id: Long)
}

@Dao
interface ToolHistoryDao {
    @Query("SELECT * FROM tool_history WHERE toolType = :toolType ORDER BY createdAt DESC LIMIT 80")
    fun observeByTool(toolType: String): Flow<List<ToolHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: ToolHistoryEntity): Long

    @Query("DELETE FROM tool_history WHERE id = :id")
    suspend fun deleteHistory(id: Long)

    @Query("DELETE FROM tool_history WHERE toolType = :toolType")
    suspend fun clearByTool(toolType: String)
}

