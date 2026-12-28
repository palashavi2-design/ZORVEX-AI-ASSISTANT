package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.automation.RoutineStep
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.RoutineLogEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationScreen(
    routines: List<AutomationRoutineEntity>,
    logs: List<RoutineLogEntity>,
    onSaveRoutine: (Long, String, String, String, String, List<RoutineStep>) -> Unit,
    onToggleRoutine: (AutomationRoutineEntity, Boolean) -> Unit,
    onRunRoutine: (AutomationRoutineEntity) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onClearLogs: () -> Unit
) {
    var showBuilderDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<AutomationRoutineEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showBuilderDialog = true
                },
                containerColor = ElectricCyan,
                modifier = Modifier.testTag("automation_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create automation routine")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Smart Automation Routines", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                Text(
                    "Build voice, time-scheduled, or manual multi-step workflows.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(routines, key = { it.id }) { routine ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(routine.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${routine.triggerType}: \"${routine.triggerValue}\"",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Text(
                                routine.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = routine.isEnabled,
                            onCheckedChange = { onToggleRoutine(routine, it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRunRoutine(routine) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run Now")
                        }
                        OutlinedButton(onClick = {
                            editingRoutine = routine
                            showBuilderDialog = true
                        }) {
                            Text("Edit")
                        }
                        IconButton(onClick = { onDeleteRoutine(routine.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete routine", tint = CrimsonAlert)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Execution History (${logs.size})", style = MaterialTheme.typography.titleMedium)
                    if (logs.isNotEmpty()) {
                        OutlinedButton(onClick = onClearLogs) { Text("Clear Logs") }
                    }
                }
            }

            items(logs, key = { it.id }) { log ->
                val badgeColor = when (log.status) {
                    "SUCCESS" -> EmeraldPulse
                    "PARTIAL" -> AmberTelemetry
                    else -> CrimsonAlert
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(log.routineName, style = MaterialTheme.typography.titleSmall)
                            Text(log.status, style = MaterialTheme.typography.labelMedium, color = badgeColor)
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()).format(Date(log.executedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showBuilderDialog) {
        RoutineBuilderDialog(
            existing = editingRoutine,
            onDismiss = { showBuilderDialog = false },
            onSave = { id, name, desc, tType, tVal, steps ->
                onSaveRoutine(id, name, desc, tType, tVal, steps)
                showBuilderDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineBuilderDialog(
    existing: AutomationRoutineEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, List<RoutineStep>) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var triggerType by remember { mutableStateOf(existing?.triggerType ?: "VOICE") }
    var triggerValue by remember { mutableStateOf(existing?.triggerValue ?: "focus mode") }
    val steps = remember {
        mutableStateListOf<RoutineStep>().apply {
            if (existing == null) {
                add(RoutineStep("DND", "on"))
                add(RoutineStep("VOLUME_MEDIA", "20"))
            }
        }
    }
    var customValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Routine" else "Edit Routine", color = ElectricCyan) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("VOICE", "TIME", "MANUAL").forEach { type ->
                        FilterChip(
                            selected = triggerType == type,
                            onClick = { triggerType = type },
                            label = { Text(type) }
                        )
                    }
                }
                OutlinedTextField(
                    value = triggerValue,
                    onValueChange = { triggerValue = it },
                    label = { Text(if (triggerType == "TIME") "Time (HH:mm)" else "Trigger Phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Add Steps:", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = customValue,
                    onValueChange = { customValue = it },
                    label = { Text("App name / % / reminder text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(selected = false, onClick = { steps.add(RoutineStep("DND", "on")) }, label = { Text("+ DND On") })
                    FilterChip(selected = false, onClick = { steps.add(RoutineStep("FLASHLIGHT", "on")) }, label = { Text("+ Torch On") })
                    FilterChip(
                        selected = false,
                        onClick = { steps.add(RoutineStep("VOLUME_MEDIA", customValue.ifBlank { "30" })) },
                        label = { Text("+ Media Vol") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { steps.add(RoutineStep("BATTERY_REPORT", "full")) },
                        label = { Text("+ Battery") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { steps.add(RoutineStep("REMINDER", "25|${customValue.ifBlank { "Routine Timer" }}")) },
                        label = { Text("+ 25m Timer") }
                    )
                    if (customValue.isNotBlank()) {
                        FilterChip(
                            selected = false,
                            onClick = { steps.add(RoutineStep("LAUNCH_APP", customValue)) },
                            label = { Text("+ Launch $customValue") }
                        )
                    }
                }
                Text(
                    "Steps (${steps.size}): " + steps.joinToString(" -> ") { "${it.type}(${it.value})" },
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && steps.isNotEmpty()) {
                        onSave(existing?.id ?: 0L, name, description.ifBlank { "Custom routine" }, triggerType, triggerValue, steps.toList())
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
