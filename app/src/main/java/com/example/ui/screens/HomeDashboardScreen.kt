package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AssistantState
import com.example.core.BatteryTelemetry
import com.example.core.NavRoute
import com.example.core.NetworkTelemetry
import com.example.core.PermissionStatusSnapshot
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.PcCompanionEntity
import com.example.data.local.SmartHomeDeviceEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.components.GlassCard
import com.example.ui.components.TelemetryChip
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.components.ZorvexCoreOrb
import com.example.ui.components.ZorvexMetallicZEmblem
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.BrightCyan
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.wakeword.WakeWordStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    settings: ZorvexSettingsState,
    assistantState: AssistantState,
    amplitude: Float,
    battery: BatteryTelemetry,
    network: NetworkTelemetry,
    permissions: PermissionStatusSnapshot,
    flashlightOn: Boolean,
    dndEnabled: Boolean,
    wakeStatus: WakeWordStatus,
    backgroundRunning: Boolean,
    sessions: List<ChatSessionEntity>,
    routines: List<AutomationRoutineEntity>,
    smartHomeDevices: List<SmartHomeDeviceEntity>,
    pcCompanions: List<PcCompanionEntity>,
    onStartVoice: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleBackgroundMode: (Boolean) -> Unit,
    onOpenFloating: () -> Unit,
    onRunRoutine: (AutomationRoutineEntity) -> Unit,
    onOpenSession: (Long) -> Unit,
    onNavigate: (NavRoute) -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    var quickText by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshTelemetry()
        if (granted) onStartVoice()
    }

    val bgPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        onRefreshTelemetry()
        if (result[Manifest.permission.RECORD_AUDIO] == true) {
            onToggleBackgroundMode(true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Core HUD
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ElectricCyan.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ZorvexMetallicZEmblem(
                                size = 44.dp,
                                assistantState = assistantState,
                                animated = true
                            )
                            Column {
                                Text(
                                    text = "ZORVEX AI",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Beyond Intelligence.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TelemetryChip(
                            icon = Icons.Default.Bolt,
                            label = assistantState.label,
                            accentColor = when (assistantState) {
                                AssistantState.LISTENING -> ElectricCyan
                                AssistantState.SPEAKING -> EmeraldPulse
                                AssistantState.ERROR -> CrimsonAlert
                                else -> CobaltBlue
                            }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    ZorvexCoreOrb(
                        state = assistantState,
                        amplitude = amplitude,
                        orbSize = 168.dp,
                        modifier = Modifier.testTag("home_core_orb"),
                        onClick = {
                            if (permissions.microphoneGranted) {
                                onStartVoice()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    VoiceWaveformVisualizer(
                        amplitude = amplitude,
                        state = assistantState,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(34.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (permissions.microphoneGranted) {
                                    onStartVoice()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_voice_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Speak to ZORVEX")
                        }

                        FilledTonalButton(
                            onClick = onOpenFloating,
                            modifier = Modifier.testTag("home_floating_button")
                        ) {
                            Text("Floating Orb")
                        }

                        IconButton(onClick = onToggleMute) {
                            Icon(
                                imageVector = if (settings.micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = if (settings.micMuted) "Unmute mic" else "Mute mic",
                                tint = if (settings.micMuted) CrimsonAlert else EmeraldPulse
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickText,
                            onValueChange = { quickText = it },
                            placeholder = { Text("Ask ZORVEX or command device...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_input")
                        )
                        IconButton(
                            onClick = {
                                if (quickText.isNotBlank()) {
                                    onQuickCommand(quickText)
                                    quickText = ""
                                }
                            },
                            modifier = Modifier.testTag("home_quick_send")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send quick command", tint = ElectricCyan)
                        }
                    }
                }
            }
        }

        // System Telemetry Row
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(
                    icon = Icons.Default.BatteryChargingFull,
                    label = "${battery.percentage}% • ${battery.chargingSource}",
                    accentColor = if (battery.percentage < 20) AmberTelemetry else EmeraldPulse
                )
                TelemetryChip(
                    icon = if (network.isConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                    label = if (network.isConnected) "${network.transportType} Online" else "Offline Mode",
                    accentColor = if (network.isConnected) ElectricCyan else CrimsonAlert
                )
                TelemetryChip(
                    icon = Icons.Default.Security,
                    label = "Lang: ${settings.language.displayName.substringBefore(' ')}",
                    accentColor = BrightCyan
                )
            }
        }

        // Hey ZORVEX & Silent Background Engine Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hey ZORVEX Background Engine",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan
                        )
                        Text(
                            text = if (backgroundRunning) wakeStatus.label else "Disabled (Explicit user consent required)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = backgroundRunning,
                        onCheckedChange = { enable ->
                            if (enable && !permissions.microphoneGranted) {
                                val perms = buildList {
                                    add(Manifest.permission.RECORD_AUDIO)
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                bgPermLauncher.launch(perms)
                            } else {
                                onToggleBackgroundMode(enable)
                            }
                        },
                        modifier = Modifier.testTag("home_bg_switch")
                    )
                }
                if (backgroundRunning) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Silent mode: ${if (settings.silentBackgroundMode) "ON (text/notification only)" else "OFF (spoken voice)"} • Persistent notification active.",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPulse
                    )
                }
            }
        }

        // Quick Module Shortcuts & Device Controls
        item {
            Text(
                text = "Command & Intelligence Modules",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.AutoAwesome,
                    label = "Creative Studio",
                    active = false,
                    onClick = { onNavigate(NavRoute.CREATIVE_STUDIO) }
                )
                QuickActionTile(
                    icon = Icons.Default.VideoLibrary,
                    label = "Editing Studio",
                    active = false,
                    onClick = { onNavigate(NavRoute.EDITING_STUDIO) }
                )
                QuickActionTile(
                    icon = Icons.Default.Build,
                    label = "Tools Hub",
                    active = false,
                    onClick = { onNavigate(NavRoute.TOOLS_HUB) }
                )
                QuickActionTile(
                    icon = Icons.Default.SmartDisplay,
                    label = "YouTube Plugin",
                    active = settings.youtubePluginEnabled,
                    onClick = { onNavigate(NavRoute.PLUGINS) }
                )
                QuickActionTile(
                    icon = if (flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                    label = if (flashlightOn) "Torch ON" else "Torch OFF",
                    active = flashlightOn,
                    onClick = onToggleFlashlight
                )
                QuickActionTile(
                    icon = Icons.Default.NotificationsOff,
                    label = if (dndEnabled) "DND ON" else "DND",
                    active = dndEnabled,
                    onClick = onToggleDnd
                )
                QuickActionTile(
                    icon = Icons.Default.CameraAlt,
                    label = "Vision",
                    active = false,
                    onClick = { onNavigate(NavRoute.VISION) }
                )
                QuickActionTile(
                    icon = Icons.Default.Description,
                    label = "Docs & PDF",
                    active = false,
                    onClick = { onNavigate(NavRoute.DOCUMENTS) }
                )
                QuickActionTile(
                    icon = Icons.Default.Home,
                    label = "Smart Home",
                    active = smartHomeDevices.isNotEmpty(),
                    onClick = { onNavigate(NavRoute.SMART_HOME) }
                )
                QuickActionTile(
                    icon = Icons.Default.Computer,
                    label = "PC Link",
                    active = pcCompanions.any { it.isConnected },
                    onClick = { onNavigate(NavRoute.PC_COMPANION) }
                )
            }
        }

        // Automation Shortcuts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Automation Shortcuts",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "View all",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan,
                    modifier = Modifier.clickable { onNavigate(NavRoute.AUTOMATION) }
                )
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(routines, key = { it.id }) { routine ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable { onRunRoutine(routine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Column {
                                Text(routine.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(routine.triggerType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Connected Devices Summary
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Connected Ecosystem", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Smart Home: ${if (smartHomeDevices.isEmpty()) "Not paired" else "${smartHomeDevices.size} entity(s) synced"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "PC Companion: ${pcCompanions.firstOrNull()?.let { "${it.deviceName} (${it.statusSummary})" } ?: "No PC paired"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Recent Conversations
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Conversations", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Open Chat",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan,
                    modifier = Modifier.clickable { onNavigate(NavRoute.CHAT) }
                )
            }
            Spacer(Modifier.height(8.dp))
            if (sessions.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No saved conversations yet. Start a chat or say 'Hey ZORVEX' to begin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sessions.take(4).forEach { session ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenSession(session.id)
                                    onNavigate(NavRoute.CHAT)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ChatBubble, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) ElectricCyan.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (active) ElectricCyan else MaterialTheme.colorScheme.outline),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
