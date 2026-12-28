package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.LiveConnectionState
import com.example.core.AssistantState
import com.example.core.PermissionStatusSnapshot
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.components.GlassCard
import com.example.ui.components.TelemetryChip
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.components.ZorvexCoreOrb
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.wakeword.WakeWordStatus

@Composable
fun VoiceAssistantScreen(
    settings: ZorvexSettingsState,
    assistantState: AssistantState,
    amplitude: Float,
    partialTranscript: String,
    floatingResponse: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    liveState: LiveConnectionState,
    wakeStatus: WakeWordStatus,
    wakeLastHeard: String,
    backgroundRunning: Boolean,
    permissions: PermissionStatusSnapshot,
    onStartStandardVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onToggleGeminiLive: () -> Unit,
    onToggleBackgroundMode: (Boolean) -> Unit,
    onToggleSilentBackground: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onOpenFloating: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) onStartStandardVoice()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ElectricCyan.copy(alpha = 0.6f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TelemetryChip(
                        icon = Icons.Default.GraphicEq,
                        label = when (liveState) {
                            is LiveConnectionState.Active -> "GEMINI LIVE AUDIO ACTIVE"
                            is LiveConnectionState.Connecting -> "CONNECTING GEMINI LIVE..."
                            else -> "STATE: ${assistantState.label}"
                        },
                        accentColor = if (liveState is LiveConnectionState.Active) EmeraldPulse else ElectricCyan
                    )

                    Spacer(Modifier.height(14.dp))

                    ZorvexCoreOrb(
                        state = assistantState,
                        amplitude = amplitude,
                        orbSize = 186.dp,
                        onClick = {
                            if (!permissions.microphoneGranted) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (isListening || isSpeaking) {
                                onStopVoice()
                            } else {
                                onStartStandardVoice()
                            }
                        }
                    )

                    Spacer(Modifier.height(12.dp))

                    VoiceWaveformVisualizer(
                        amplitude = amplitude,
                        state = assistantState,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    )

                    Spacer(Modifier.height(10.dp))

                    if (partialTranscript.isNotBlank()) {
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricCyan
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    Text(
                        text = floatingResponse.ifBlank { "Tap Speak for voice command, or launch Gemini Live for real-time voice." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (liveState is LiveConnectionState.Error) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = liveState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!permissions.microphoneGranted) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (isListening || isSpeaking) {
                                    onStopVoice()
                                } else {
                                    onStartStandardVoice()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("voice_tap_to_talk"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) CrimsonAlert else ElectricCyan
                            )
                        ) {
                            Icon(
                                if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isListening) "Stop" else "Tap to Talk")
                        }

                        FilledTonalButton(
                            onClick = {
                                if (!permissions.microphoneGranted) {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    onToggleGeminiLive()
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("voice_gemini_live_btn")
                        ) {
                            Text(if (liveState is LiveConnectionState.Active) "End Live" else "Gemini Live")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleMute,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (settings.micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (settings.micMuted) "Unmute Mic" else "Mute Mic")
                        }
                        OutlinedButton(
                            onClick = onOpenFloating,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.BubbleChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Floating Orb")
                        }
                    }
                }
            }
        }

        // Hey ZORVEX Wake Word & Silent Background Engine Controls
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Hey ZORVEX Wake-Word & Silent Background Engine",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Status: ${if (backgroundRunning) wakeStatus.label else "Stopped"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (wakeLastHeard.isNotBlank()) {
                    Text(
                        text = "Last local phrase: $wakeLastHeard",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Wake-Word Service", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Runs a visible foreground notification with mic indicator & one-tap Stop.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = backgroundRunning,
                        onCheckedChange = onToggleBackgroundMode,
                        modifier = Modifier.testTag("voice_bg_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Silent Background Responses", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Suppresses spoken announcements in background mode (displays text bubble only).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.silentBackgroundMode,
                        onCheckedChange = onToggleSilentBackground
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (!permissions.overlayGranted) {
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Overlay Permission (Draw Over Other Apps)")
                    }
                } else {
                    Text(
                        text = "System Overlay permission granted — Floating AI orb can appear over other apps.",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPulse
                    )
                }
            }
        }
    }
}
