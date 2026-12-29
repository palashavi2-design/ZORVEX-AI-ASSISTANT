package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        AutomationRoutineEntity::class,
        RoutineLogEntity::class,
        DocumentRecordEntity::class,
        NotificationRecordEntity::class,
        MemoryItemEntity::class,
        SmartHomeIntegrationEntity::class,
        SmartHomeDeviceEntity::class,
        PcCompanionEntity::class,
        SecurityAuditEntity::class,
        CreativeAssetEntity::class,
        EditorProjectEntity::class,
        ToolHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ZorvexDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun automationDao(): AutomationDao
    abstract fun documentDao(): DocumentDao
    abstract fun notificationDao(): NotificationDao
    abstract fun memoryDao(): MemoryDao
    abstract fun smartHomeDao(): SmartHomeDao
    abstract fun pcCompanionDao(): PcCompanionDao
    abstract fun securityAuditDao(): SecurityAuditDao
    abstract fun creativeAssetDao(): CreativeAssetDao
    abstract fun editorProjectDao(): EditorProjectDao
    abstract fun toolHistoryDao(): ToolHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: ZorvexDatabase? = null

        fun getInstance(context: Context): ZorvexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZorvexDatabase::class.java,
                    "zorvex_ai.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
