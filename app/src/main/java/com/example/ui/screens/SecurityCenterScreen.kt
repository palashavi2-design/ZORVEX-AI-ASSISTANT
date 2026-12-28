package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.PermissionStatusSnapshot
import com.example.data.local.SecurityAuditEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.security.CommandAllowlist
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun SecurityCenterScreen(
    settings: ZorvexSettingsState,
    permissions: PermissionStatusSnapshot,
    keystoreActive: Boolean,
    backgroundRunning: Boolean,
    audits: List<SecurityAuditEntity>,
    onOpenAppSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onToggleConfirmSensitive: (Boolean) -> Unit,
    onStopBackgroundMode: () -> Unit,
    onDisconnectAllDevices: () -> Unit,
    onClearConversations: () -> Unit,
    onClearMemories: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Security & Privacy Center", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Keystore AES-256-GCM: ${if (keystoreActive) "Active (Hardware/TEE backed)" else "Software fallback"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (keystoreActive) EmeraldPulse else AmberTelemetry
                )
                Text(
                    "Gemini Attestation: Firebase App Check enabled • Zero permanent API keys in APK",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldPulse
                )
                Text(
                    "Session AI Requests Logged: ${settings.aiRequestsCount}",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Require Confirmation for Sensitive Actions", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.confirmSensitiveActions, onCheckedChange = onToggleConfirmSensitive)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Permission Status", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                PermissionRow("Microphone", permissions.microphoneGranted, onOpenAppSettings)
                PermissionRow("Camera", permissions.cameraGranted, onOpenAppSettings)
                PermissionRow("Location", permissions.locationGranted, onOpenAppSettings)
                PermissionRow("Floating Overlay", permissions.overlayGranted, onOpenOverlaySettings)
                PermissionRow("Notification Access", permissions.notificationListenerGranted, onOpenListenerSettings)
                PermissionRow("Do Not Disturb Policy", permissions.dndPolicyGranted, onOpenDndSettings)
                PermissionRow("Write System Settings", permissions.writeSettingsGranted, onOpenWriteSettings)
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Emergency & Data Controls", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (backgroundRunning) {
                        Button(onClick = onStopBackgroundMode, modifier = Modifier.fillMaxWidth()) {
                            Text("Stop Background Mic & Wake-Word Engine")
                        }
                    }
                    OutlinedButton(onClick = onDisconnectAllDevices, modifier = Modifier.fillMaxWidth()) {
                        Text("Disconnect All Smart Home & PC Devices")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onClearConversations, modifier = Modifier.weight(1f)) {
                            Text("Delete Chats")
                        }
                        OutlinedButton(onClick = onClearMemories, modifier = Modifier.weight(1f)) {
                            Text("Delete Memory")
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Allowlisted AI Command Registry (${CommandAllowlist.registry.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Spacer(Modifier.height(6.dp))
                CommandAllowlist.registry.values.forEach { cmd ->
                    Text(
                        "• ${cmd.name} [${cmd.riskLevel.name}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text("Security Audit Log (${audits.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(audits.take(15), key = { it.id }) { audit ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("${audit.eventType} (${audit.riskLevel})", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                Text(audit.description, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (granted) "Granted" else "Not Granted",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldPulse else AmberTelemetry
            )
        }
        OutlinedButton(onClick = onAction) {
            Text(if (granted) "Manage" else "Grant")
        }
    }
}
