package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.data.local.NotificationRecordEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.AsyncTaskState
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun NotificationsScreen(
    listenerGranted: Boolean,
    settings: ZorvexSettingsState,
    notifications: List<NotificationRecordEntity>,
    summaryText: String,
    taskState: AsyncTaskState,
    onOpenListenerSettings: () -> Unit,
    onSummarize: () -> Unit,
    onClearHistory: () -> Unit,
    onToggleSpeakAloud: (Boolean) -> Unit,
    onToggleAppFilter: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var priorityFilter by remember { mutableStateOf("ALL") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Notification Assistant", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (listenerGranted) {
                        "Notification Access Enabled • OTPs, PINs & passwords are automatically redacted before storage or AI summarization."
                    } else {
                        "Notification Access Disabled. Grant explicit access if you want ZORVEX to categorize and summarize notifications."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (listenerGranted) EmeraldPulse else AmberTelemetry
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenListenerSettings, modifier = Modifier.weight(1f)) {
                        Text(if (listenerGranted) "Listener Settings" else "Enable Access")
                    }
                    Button(onClick = onSummarize, modifier = Modifier.weight(1f)) {
                        Text("AI Briefing")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Read High-Priority Alerts Aloud", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.speakNotificationsAloud, onCheckedChange = onToggleSpeakAloud)
                }
            }
        }

        if (summaryText.isNotBlank() || taskState is AsyncTaskState.Error) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Priority Summary", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (taskState is AsyncTaskState.Error) taskState.message else summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (taskState is AsyncTaskState.Error) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search notification history") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "HIGH", "NORMAL", "LOW").forEach { level ->
                    FilterChip(
                        selected = priorityFilter == level,
                        onClick = { priorityFilter = level },
                        label = { Text(level) }
                    )
                }
                if (notifications.isNotEmpty()) {
                    OutlinedButton(onClick = onClearHistory) { Text("Clear") }
                }
            }
        }

        val filtered = notifications.filter { n ->
            (priorityFilter == "ALL" || n.priority == priorityFilter) &&
                (searchQuery.isBlank() || n.title.contains(searchQuery, true) || n.body.contains(searchQuery, true) || n.appLabel.contains(searchQuery, true))
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No captured notifications match your filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val isFiltered = item.packageName in settings.filteredNotificationPackages
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.appLabel} • ${item.priority}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        FilterChip(
                            selected = isFiltered,
                            onClick = { onToggleAppFilter(item.packageName) },
                            label = { Text(if (isFiltered) "Muted App" else "Active") }
                        )
                    }
                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
