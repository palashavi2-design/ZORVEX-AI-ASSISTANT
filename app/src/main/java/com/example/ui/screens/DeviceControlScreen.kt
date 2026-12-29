package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.BatteryTelemetry
import com.example.core.NetworkTelemetry
import com.example.core.PermissionStatusSnapshot
import com.example.devicecontrol.InstalledAppInfo
import com.example.devicecontrol.VolumeSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun DeviceControlScreen(
    battery: BatteryTelemetry,
    network: NetworkTelemetry,
    permissions: PermissionStatusSnapshot,
    volumes: VolumeSnapshot,
    brightnessPercent: Int,
    flashlightOn: Boolean,
    dndEnabled: Boolean,
    bluetoothStatus: String,
    locationStatus: String,
    installedApps: List<InstalledAppInfo>,
    statusMessage: String?,
    onLoadApps: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onSetVolume: (String, Int) -> Unit,
    onSetBrightness: (Int) -> Unit,
    onOpenWriteSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onToggleDnd: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onFetchLocation: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onCreateAlarm: (Int, Int, String) -> Unit,
    onScheduleReminder: (String, Long) -> Unit,
    onRequestDialer: (String) -> Unit,
    onRequestSms: (String, String) -> Unit,
    onRefresh: () -> Unit,
    hardwareSummary: String = "",
    onOpenLocationSettings: () -> Unit = {},
    onLaunchCamera: () -> Unit = {},
    onShareText: (String) -> Unit = {}
) {
    LaunchedEffect(Unit) {
        onLoadApps()
        onRefresh()
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefresh()
        onFetchLocation()
    }

    var phoneInput by remember { mutableStateOf("") }
    var smsInput by remember { mutableStateOf("") }
    var reminderTitle by remember { mutableStateOf("") }
    var reminderMins by remember { mutableStateOf("10") }
    var appFilter by remember { mutableStateOf("") }
    var brightnessSlider by remember(brightnessPercent) { mutableFloatStateOf(brightnessPercent.toFloat()) }
    var mediaVolSlider by remember(volumes.media) {
        mutableFloatStateOf((volumes.media.toFloat() / volumes.mediaMax) * 100f)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!statusMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricCyan.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Battery & Hardware Telemetry Dashboard
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Device & Battery Telemetry", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Charge: ${battery.percentage}% (${battery.chargingSource}) • Health: ${battery.healthLabel}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Temperature: ${battery.temperatureCelsius}°C • Voltage: ${battery.voltageMv} mV",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hardwareSummary.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        hardwareSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPulse
                    )
                }
            }
        }

        // Hardware Toggles: Flashlight & DND
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Hardware & Policy Controls", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Flashlight Torch", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = flashlightOn,
                        onCheckedChange = { onToggleFlashlight() },
                        modifier = Modifier.testTag("device_flashlight_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Do Not Disturb", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (permissions.dndPolicyGranted) "Policy access granted" else "Policy access required",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (permissions.dndPolicyGranted) {
                        Switch(checked = dndEnabled, onCheckedChange = onToggleDnd)
                    } else {
                        OutlinedButton(onClick = onOpenDndSettings) {
                            Text("Grant DND")
                        }
                    }
                }
            }
        }

        // Volume & Brightness
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Audio & Display", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Text("Media Volume: ${mediaVolSlider.toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = mediaVolSlider,
                    onValueChange = { mediaVolSlider = it },
                    valueRange = 0f..100f,
                    onValueChangeFinished = { onSetVolume("media", mediaVolSlider.toInt()) }
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Brightness: ${brightnessSlider.toInt()}%", style = MaterialTheme.typography.labelLarge)
                    if (!permissions.writeSettingsGranted) {
                        OutlinedButton(onClick = onOpenWriteSettings) {
                            Text("Enable Write Settings")
                        }
                    }
                }
                Slider(
                    value = brightnessSlider,
                    onValueChange = { brightnessSlider = it },
                    valueRange = 5f..100f,
                    enabled = permissions.writeSettingsGranted,
                    onValueChangeFinished = { onSetBrightness(brightnessSlider.toInt()) }
                )
            }
        }

        // Connectivity & Location
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Connectivity & Location", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Text("Network: ${network.transportType} (${network.wifiSsidOrStatus})", style = MaterialTheme.typography.bodyMedium)
                Text("Bluetooth: $bluetoothStatus", style = MaterialTheme.typography.bodyMedium)
                Text("Location: $locationStatus", style = MaterialTheme.typography.bodySmall, color = EmeraldPulse)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onOpenWifiSettings, modifier = Modifier.weight(1f)) {
                        Text("Wi-Fi Settings")
                    }
                    FilledTonalButton(onClick = onOpenBluetoothSettings, modifier = Modifier.weight(1f)) {
                        Text("Bluetooth")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (permissions.locationGranted) {
                                onFetchLocation()
                            } else {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (permissions.locationGranted) "Check Location" else "Grant Location")
                    }
                    OutlinedButton(
                        onClick = onOpenLocationSettings,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Location Settings")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onLaunchCamera,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Launch Camera")
                    }
                    FilledTonalButton(
                        onClick = {
                            val telemetryReport = "ZORVEX Device Telemetry:\nBattery ${battery.percentage}% (${battery.chargingSource})\nNetwork: ${network.transportType}\n$hardwareSummary"
                            onShareText(telemetryReport)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share Telemetry")
                    }
                }
            }
        }

        // Alarms & Reminders
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Alarms & Reminders", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = { reminderTitle = it },
                        label = { Text("Reminder title") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = reminderMins,
                        onValueChange = { reminderMins = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Min") },
                        modifier = Modifier.width(84.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onScheduleReminder(
                                reminderTitle.ifBlank { "ZORVEX Reminder" },
                                reminderMins.toLongOrNull() ?: 10L
                            )
                            reminderTitle = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Schedule Reminder")
                    }
                    FilledTonalButton(
                        onClick = { onCreateAlarm(7, 30, "ZORVEX Morning Brief") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Set 07:30 Alarm")
                    }
                }
            }
        }

        // Calls & SMS (Always Confirmed)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Calls & Messages (Confirmation Required)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = smsInput,
                    onValueChange = { smsInput = it },
                    label = { Text("Optional SMS message") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onRequestDialer(phoneInput) },
                        enabled = phoneInput.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Dialer")
                    }
                    FilledTonalButton(
                        onClick = { onRequestSms(phoneInput, smsInput) },
                        enabled = phoneInput.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Draft SMS")
                    }
                }
            }
        }

        // Installed Applications Launcher
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Application Launcher (${installedApps.size})", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    placeholder = { Text("Filter installed apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val filtered = installedApps.filter {
                    appFilter.isBlank() || it.label.contains(appFilter, ignoreCase = true)
                }.take(18)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.clickable { onLaunchApp(app.packageName) }
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
