package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AiPersonality
import com.example.core.SupportedLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zorvexDataStore: DataStore<Preferences> by preferencesDataStore(name = "zorvex_settings")

data class ZorvexSettingsState(
    val language: SupportedLanguage = SupportedLanguage.ENGLISH,
    val personality: AiPersonality = AiPersonality.JARVIS_TACTICAL,
    val voiceName: String = "Kore",
    val voiceSpeed: Float = 1.0f,
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hey ZORVEX",
    val backgroundModeEnabled: Boolean = false,
    val silentBackgroundMode: Boolean = true,
    val floatingAssistantEnabled: Boolean = true,
    val micMuted: Boolean = false,
    val useGeminiLive: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    val memoryEnabled: Boolean = true,
    val temporaryChatMode: Boolean = false,
    val confirmSensitiveActions: Boolean = true,
    val speakNotificationsAloud: Boolean = false,
    val filteredNotificationPackages: Set<String> = emptySet(),
    val userName: String = "Commander",
    val userRole: String = "Personal Operator",
    val customInstructions: String = "",
    val aiRequestsCount: Int = 0,
    val seededDefaults: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val rgbEdgeLightingEnabled: Boolean = true,
    val voiceResponseEnabled: Boolean = true,
    val notificationSoundEnabled: Boolean = false,
    val floatingPosX: Int = 24,
    val floatingPosY: Int = 180,
    val editorDefaultResolution: String = "1080p",
    val editorDefaultFps: Int = 30,
    val editorDefaultFormat: String = "MP4",
    val youtubePluginEnabled: Boolean = true,
    val youtubeConfirmLaunch: Boolean = false
)

class ZorvexPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val PERSONALITY = stringPreferencesKey("ai_personality")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val BACKGROUND_MODE = booleanPreferencesKey("background_mode_enabled")
        val SILENT_BACKGROUND = booleanPreferencesKey("silent_background_mode")
        val FLOATING_ASSISTANT = booleanPreferencesKey("floating_assistant_enabled")
        val MIC_MUTED = booleanPreferencesKey("mic_muted")
        val USE_GEMINI_LIVE = booleanPreferencesKey("use_gemini_live")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val TEMP_CHAT_MODE = booleanPreferencesKey("temp_chat_mode")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val SPEAK_NOTIFS = booleanPreferencesKey("speak_notifications_aloud")
        val FILTERED_NOTIF_PKGS = stringSetPreferencesKey("filtered_notif_pkgs")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_ROLE = stringPreferencesKey("user_role")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val AI_REQUESTS_COUNT = intPreferencesKey("ai_requests_count")
        val SEEDED_DEFAULTS = booleanPreferencesKey("seeded_defaults")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val RGB_EDGE_LIGHTING = booleanPreferencesKey("rgb_edge_lighting")
        val VOICE_RESPONSE_ENABLED = booleanPreferencesKey("voice_response_enabled")
        val NOTIFICATION_SOUND_ENABLED = booleanPreferencesKey("notification_sound_enabled")
        val FLOATING_POS_X = intPreferencesKey("floating_pos_x")
        val FLOATING_POS_Y = intPreferencesKey("floating_pos_y")
        val EDITOR_RES = stringPreferencesKey("editor_default_res")
        val EDITOR_FPS = intPreferencesKey("editor_default_fps")
        val EDITOR_FMT = stringPreferencesKey("editor_default_fmt")
        val YOUTUBE_PLUGIN_ENABLED = booleanPreferencesKey("youtube_plugin_enabled")
        val YOUTUBE_CONFIRM_LAUNCH = booleanPreferencesKey("youtube_confirm_launch")
    }

    val settingsFlow: Flow<ZorvexSettingsState> = context.zorvexDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: SupportedLanguage.ENGLISH.code
        val personalityId = prefs[Keys.PERSONALITY] ?: AiPersonality.JARVIS_TACTICAL.id
        ZorvexSettingsState(
            language = SupportedLanguage.entries.find { it.code == langCode } ?: SupportedLanguage.ENGLISH,
            personality = AiPersonality.entries.find { it.id == personalityId } ?: AiPersonality.JARVIS_TACTICAL,
            voiceName = prefs[Keys.VOICE_NAME] ?: "Kore",
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakePhrase = prefs[Keys.WAKE_PHRASE] ?: "Hey ZORVEX",
            backgroundModeEnabled = prefs[Keys.BACKGROUND_MODE] ?: false,
            silentBackgroundMode = prefs[Keys.SILENT_BACKGROUND] ?: true,
            floatingAssistantEnabled = prefs[Keys.FLOATING_ASSISTANT] ?: true,
            micMuted = prefs[Keys.MIC_MUTED] ?: false,
            useGeminiLive = prefs[Keys.USE_GEMINI_LIVE] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            temporaryChatMode = prefs[Keys.TEMP_CHAT_MODE] ?: false,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            speakNotificationsAloud = prefs[Keys.SPEAK_NOTIFS] ?: false,
            filteredNotificationPackages = prefs[Keys.FILTERED_NOTIF_PKGS] ?: emptySet(),
            userName = prefs[Keys.USER_NAME] ?: "Commander",
            userRole = prefs[Keys.USER_ROLE] ?: "Personal Operator",
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS] ?: "",
            aiRequestsCount = prefs[Keys.AI_REQUESTS_COUNT] ?: 0,
            seededDefaults = prefs[Keys.SEEDED_DEFAULTS] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            rgbEdgeLightingEnabled = prefs[Keys.RGB_EDGE_LIGHTING] ?: true,
            voiceResponseEnabled = prefs[Keys.VOICE_RESPONSE_ENABLED] ?: true,
            notificationSoundEnabled = prefs[Keys.NOTIFICATION_SOUND_ENABLED] ?: false,
            floatingPosX = prefs[Keys.FLOATING_POS_X] ?: 24,
            floatingPosY = prefs[Keys.FLOATING_POS_Y] ?: 180,
            editorDefaultResolution = prefs[Keys.EDITOR_RES] ?: "1080p",
            editorDefaultFps = prefs[Keys.EDITOR_FPS] ?: 30,
            editorDefaultFormat = prefs[Keys.EDITOR_FMT] ?: "MP4",
            youtubePluginEnabled = prefs[Keys.YOUTUBE_PLUGIN_ENABLED] ?: true,
            youtubeConfirmLaunch = prefs[Keys.YOUTUBE_CONFIRM_LAUNCH] ?: false
        )
    }

    suspend fun setLanguage(language: SupportedLanguage) {
        context.zorvexDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setPersonality(personality: AiPersonality) {
        context.zorvexDataStore.edit { it[Keys.PERSONALITY] = personality.id }
    }

    suspend fun setVoiceName(voice: String) {
        context.zorvexDataStore.edit { it[Keys.VOICE_NAME] = voice }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.zorvexDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setBackgroundModeEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.BACKGROUND_MODE] = enabled }
    }

    suspend fun setSilentBackgroundMode(silent: Boolean) {
        context.zorvexDataStore.edit { it[Keys.SILENT_BACKGROUND] = silent }
    }

    suspend fun setFloatingAssistantEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.FLOATING_ASSISTANT] = enabled }
    }

    suspend fun setMicMuted(muted: Boolean) {
        context.zorvexDataStore.edit { it[Keys.MIC_MUTED] = muted }
    }

    suspend fun setUseGeminiLive(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.USE_GEMINI_LIVE] = enabled }
    }

    suspend fun setDarkThemeEnabled(dark: Boolean) {
        context.zorvexDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setTemporaryChatMode(temp: Boolean) {
        context.zorvexDataStore.edit { it[Keys.TEMP_CHAT_MODE] = temp }
    }

    suspend fun setConfirmSensitiveActions(confirm: Boolean) {
        context.zorvexDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = confirm }
    }

    suspend fun setSpeakNotificationsAloud(speak: Boolean) {
        context.zorvexDataStore.edit { it[Keys.SPEAK_NOTIFS] = speak }
    }

    suspend fun toggleFilteredNotificationPackage(packageName: String) {
        context.zorvexDataStore.edit { prefs ->
            val current = prefs[Keys.FILTERED_NOTIF_PKGS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(packageName)) current.remove(packageName)
            prefs[Keys.FILTERED_NOTIF_PKGS] = current
        }
    }

    suspend fun updateProfile(name: String, role: String, customInstructions: String) {
        context.zorvexDataStore.edit {
            it[Keys.USER_NAME] = name.ifBlank { "Commander" }
            it[Keys.USER_ROLE] = role.ifBlank { "Personal Operator" }
            it[Keys.CUSTOM_INSTRUCTIONS] = customInstructions
        }
    }

    suspend fun incrementAiRequestCount() {
        context.zorvexDataStore.edit {
            val current = it[Keys.AI_REQUESTS_COUNT] ?: 0
            it[Keys.AI_REQUESTS_COUNT] = current + 1
        }
    }

    suspend fun markDefaultsSeeded() {
        context.zorvexDataStore.edit { it[Keys.SEEDED_DEFAULTS] = true }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.zorvexDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setRgbEdgeLightingEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.RGB_EDGE_LIGHTING] = enabled }
    }

    suspend fun setVoiceResponseEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.VOICE_RESPONSE_ENABLED] = enabled }
    }

    suspend fun setNotificationSoundEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.NOTIFICATION_SOUND_ENABLED] = enabled }
    }

    suspend fun setFloatingPosition(x: Int, y: Int) {
        context.zorvexDataStore.edit {
            it[Keys.FLOATING_POS_X] = x
            it[Keys.FLOATING_POS_Y] = y
        }
    }

    suspend fun setEditorExportDefaults(resolution: String, fps: Int, format: String) {
        context.zorvexDataStore.edit {
            it[Keys.EDITOR_RES] = resolution
            it[Keys.EDITOR_FPS] = fps
            it[Keys.EDITOR_FMT] = format
        }
    }

    suspend fun setYoutubePluginEnabled(enabled: Boolean) {
        context.zorvexDataStore.edit { it[Keys.YOUTUBE_PLUGIN_ENABLED] = enabled }
    }

    suspend fun setYoutubeConfirmLaunch(confirm: Boolean) {
        context.zorvexDataStore.edit { it[Keys.YOUTUBE_CONFIRM_LAUNCH] = confirm }
    }
}
