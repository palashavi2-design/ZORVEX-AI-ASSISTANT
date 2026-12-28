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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.SmartHomeDeviceEntity
import com.example.data.local.SmartHomeIntegrationEntity
import com.example.ui.AsyncTaskState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun SmartHomeScreen(
    integration: SmartHomeIntegrationEntity?,
    devices: List<SmartHomeDeviceEntity>,
    taskState: AsyncTaskState,
    onConnect: (String, String, String) -> Unit,
    onRefresh: () -> Unit,
    onControlDevice: (SmartHomeDeviceEntity, Boolean) -> Unit,
    onDisconnect: () -> Unit
) {
    var name by remember { mutableStateOf(integration?.name ?: "Home Assistant") }
    var baseUrl by remember { mutableStateOf(integration?.baseUrl ?: "http://homeassistant.local:8123") }
    var token by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Home Assistant Integration", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Connect directly to your Home Assistant server using a Long-Lived Access Token (encrypted locally). ZORVEX never invents device statuses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                if (integration == null || !integration.isConnected) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Hub Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Home Assistant URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Long-Lived Access Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onConnect(name, baseUrl, token) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pair & Sync Devices")
                    }
                } else {
                    Text(
                        "Connected: ${integration.name} (${integration.baseUrl})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldPulse
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                            Text("Sync States")
                        }
                        OutlinedButton(onClick = onDisconnect, modifier = Modifier.weight(1f)) {
                            Text("Disconnect")
                        }
                    }
                }
            }
        }

        if (taskState is AsyncTaskState.Error) {
            item {
                Text(taskState.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
            }
        } else if (taskState is AsyncTaskState.Success) {
            item {
                Text(taskState.text, color = EmeraldPulse, style = MaterialTheme.typography.bodyMedium)
            }
        }

        items(devices, key = { it.entityId }) { device ->
            val isOn = device.state.equals("on", ignoreCase = true)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(device.friendlyName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${device.entityId} • State: ${device.state}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (device.domain == "scene") {
                        Button(onClick = { onControlDevice(device, true) }) {
                            Text("Activate")
                        }
                    } else if (device.domain in setOf("light", "switch", "fan")) {
                        Switch(checked = isOn, onCheckedChange = { onControlDevice(device, it) })
                    }
                }
            }
        }
    }
}
