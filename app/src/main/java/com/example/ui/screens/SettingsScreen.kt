package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.NavRoute
import com.example.core.SupportedLanguage
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.components.GlassCard
import com.example.ui.theme.ElectricCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ZorvexSettingsState,
    backgroundRunning: Boolean,
    onSelectLanguage: (SupportedLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSetVoiceSpeed: (Float) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onToggleSilentBackground: (Boolean) -> Unit,
    onToggleFloating: (Boolean) -> Unit,
    onToggleMicMute: () -> Unit,
    onToggleGeminiLive: (Boolean) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleMemory: (Boolean) -> Unit,
    onOpenBatteryOptSettings: () -> Unit,
    onNavigate: (NavRoute) -> Unit,
    userEmail: String = "",
    onSignOut: () -> Unit = {},
    onToggleRgbEdgeLighting: (Boolean) -> Unit = {},
    onToggleVoiceResponse: (Boolean) -> Unit = {},
    onToggleNotificationSound: (Boolean) -> Unit = {},
    onSetEditorDefaults: (String, Int, String) -> Unit = { _, _, _ -> },
    onClearCache: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Language & Voice", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SupportedLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Gemini Live Voice Preset", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Kore", "Fenrir", "Aoede", "Puck").forEach { v ->
                        FilterChip(
                            selected = settings.voiceName.equals(v, ignoreCase = true),
                            onClick = { onSelectVoice(v) },
                            label = { Text(v) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("TTS Speech Speed: ${"%.1f".format(settings.voiceSpeed)}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.voiceSpeed,
                    onValueChange = onSetVoiceSpeed,
                    valueRange = 0.6f..1.8f
                )
                SettingToggleRow("Prefer Gemini Live Real-Time Voice", settings.useGeminiLive, onToggleGeminiLive)
                SettingToggleRow("Voice Responses (TTS) Enabled", settings.voiceResponseEnabled, onToggleVoiceResponse)
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Wake Word, Background & Floating Mode", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                SettingToggleRow("Hey ZORVEX Background Mode", backgroundRunning, onToggleBackground)
                SettingToggleRow("Silent Background Responses", settings.silentBackgroundMode, onToggleSilentBackground)
                SettingToggleRow("Notification Sound", settings.notificationSoundEnabled, onToggleNotificationSound)
                SettingToggleRow("Floating Siri-like Assistant", settings.floatingAssistantEnabled, onToggleFloating)
                SettingToggleRow("On-Screen RGB Edge Lighting", settings.rgbEdgeLightingEnabled, onToggleRgbEdgeLighting)
                SettingToggleRow("Mute Microphone", settings.micMuted) { onToggleMicMute() }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenBatteryOptSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Battery Optimization Settings")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "OS Transparency: Android prevents background wake-word listening when the app is force-stopped, the device is powered off, or OEM battery savers terminate foreground services.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Editing Studio Export Defaults", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text("Default Resolution (${settings.editorDefaultResolution})", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("720p", "1080p", "2K", "4K").forEach { res ->
                        FilterChip(
                            selected = settings.editorDefaultResolution == res,
                            onClick = { onSetEditorDefaults(res, settings.editorDefaultFps, settings.editorDefaultFormat) },
                            label = { Text(res) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Default Frame Rate (${settings.editorDefaultFps} fps)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        FilterChip(
                            selected = settings.editorDefaultFps == fps,
                            onClick = { onSetEditorDefaults(settings.editorDefaultResolution, fps, settings.editorDefaultFormat) },
                            label = { Text("$fps fps") }
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Appearance, Memory & Shortcuts", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                SettingToggleRow("Dark Futuristic Theme", settings.darkThemeEnabled, onToggleDarkTheme)
                SettingToggleRow("AI Memory Enabled", settings.memoryEnabled, onToggleMemory)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onNavigate(NavRoute.CREATIVE_STUDIO) }) { Text("Creative Studio") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.EDITING_STUDIO) }) { Text("Editing Studio") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.TOOLS_HUB) }) { Text("Tools Hub") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.PLUGINS) }) { Text("YouTube Plugin") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.NOTIFICATIONS) }) { Text("Notifications") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.SMART_HOME) }) { Text("Smart Home") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.PC_COMPANION) }) { Text("PC Companion") }
                    OutlinedButton(onClick = { onNavigate(NavRoute.SECURITY) }) { Text("Security Center") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.weight(1f)) {
                        Text("Clear Cache")
                    }
                    OutlinedButton(onClick = onReplayOnboarding, modifier = Modifier.weight(1f)) {
                        Text("Replay Intro")
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Google Account", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (userEmail.isNotBlank()) "Signed in as $userEmail" else "Signed in with Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text("Sign Out")
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("About ZORVEX AI", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text("ZORVEX AI — Beyond Intelligence.", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Powered by Firebase AI Logic (Gemini Hydrogen & Gemini Live), Firebase Auth, Firestore, Room, DataStore, WorkManager, CameraX, and Android Keystore encryption.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
