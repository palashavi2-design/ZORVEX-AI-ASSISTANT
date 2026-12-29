package com.example.core

import android.content.Context
import com.example.ai.GeminiAiEngine
import com.example.ai.GeminiLiveManager
import com.example.automation.AutomationEngine
import com.example.data.local.ZorvexDatabase
import com.example.data.preferences.ZorvexPreferences
import com.example.devicecontrol.DeviceControlEngine
import com.example.documents.DocumentProcessor
import com.example.memory.MemoryManager
import com.example.notifications.NotificationAssistant
import com.example.pccompanion.PcCompanionEngine
import com.example.permissions.PermissionManager
import com.example.security.CryptoManager
import com.example.smarthome.SmartHomeEngine
import com.example.creative.CreativeStudioEngine
import com.example.editor.VideoEditorEngine
import com.example.plugins.AppPluginRegistry
import com.example.plugins.YouTubeAppPlugin
import com.example.plugins.YouTubeDataApiClient
import com.example.plugins.YouTubeOAuthManager
import com.example.tools.ToolsHubEngine
import com.example.vision.VisionRepository
import com.example.voice.VoiceEngine
import com.example.wakeword.WakeWordEngine

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val cryptoManager = CryptoManager()
    val database = ZorvexDatabase.getInstance(appContext)
    val preferences = ZorvexPreferences(appContext)
    val permissionManager = PermissionManager(appContext)
    val deviceControlEngine = DeviceControlEngine(appContext)
    val memoryManager = MemoryManager(database.memoryDao(), cryptoManager)
    val smartHomeEngine = SmartHomeEngine(database.smartHomeDao(), cryptoManager)
    val pcCompanionEngine = PcCompanionEngine(appContext, database.pcCompanionDao(), cryptoManager)
    val automationEngine = AutomationEngine(appContext, database.automationDao(), deviceControlEngine)
    val voiceEngine = VoiceEngine(appContext)
    val wakeWordEngine = WakeWordEngine(appContext)
    val youTubeOAuthManager = YouTubeOAuthManager(appContext, cryptoManager)
    val youTubeDataApiClient = YouTubeDataApiClient(appContext)
    val youTubeAppPlugin = YouTubeAppPlugin(appContext, database.toolHistoryDao())
    val appPluginRegistry = AppPluginRegistry(youTubeAppPlugin)
    val geminiAiEngine = GeminiAiEngine(
        preferences = preferences,
        deviceControlEngine = deviceControlEngine,
        automationEngine = automationEngine,
        memoryManager = memoryManager,
        smartHomeEngine = smartHomeEngine,
        securityAuditDao = database.securityAuditDao(),
        appPluginRegistry = appPluginRegistry,
        youTubeOAuthManager = youTubeOAuthManager,
        youTubeDataApiClient = youTubeDataApiClient
    )
    val geminiLiveManager = GeminiLiveManager(appContext, deviceControlEngine)
    val visionRepository = VisionRepository(appContext, geminiAiEngine)
    val documentProcessor = DocumentProcessor(appContext, database.documentDao(), geminiAiEngine)
    val notificationAssistant = NotificationAssistant(database.notificationDao(), geminiAiEngine)
    val creativeStudioEngine = CreativeStudioEngine(appContext, database.creativeAssetDao(), geminiAiEngine)
    val videoEditorEngine = VideoEditorEngine(appContext, database.editorProjectDao(), geminiAiEngine)
    val toolsHubEngine = ToolsHubEngine(appContext, database.toolHistoryDao(), geminiAiEngine)
    val assistantCoordinator = AssistantCoordinator(geminiAiEngine, automationEngine, voiceEngine)
}
