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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import com.example.data.preferences.ZorvexSettingsState
import com.example.memory.DecryptedMemoryItem
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan

@Composable
fun MemoryScreen(
    settings: ZorvexSettingsState,
    memories: List<DecryptedMemoryItem>,
    onSaveMemory: (Long, String, String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearAllMemories: () -> Unit,
    onClearConversations: () -> Unit,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onToggleTempMode: (Boolean) -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<DecryptedMemoryItem?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showEditor = true
                },
                containerColor = ElectricCyan
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add AI memory")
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
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("AI Memory & Context Controls", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Memories are encrypted locally via Android Keystore (AES-256-GCM) and only injected when enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Use Saved Memory in Prompts", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.memoryEnabled, onCheckedChange = onToggleMemoryEnabled)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Temporary Conversation Mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.temporaryChatMode, onCheckedChange = onToggleTempMode)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onClearConversations, modifier = Modifier.weight(1f)) {
                            Text("Clear Chats")
                        }
                        OutlinedButton(onClick = onClearAllMemories, modifier = Modifier.weight(1f)) {
                            Text("Wipe Memory")
                        }
                    }
                }
            }

            if (memories.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No saved memories yet. Tap + to store a preference, custom instruction, or note.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(memories, key = { it.id }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.category, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(item.content, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = {
                                editingItem = item
                                showEditor = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit memory", tint = ElectricCyan)
                            }
                            IconButton(onClick = { onDeleteMemory(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        var category by remember { mutableStateOf(editingItem?.category ?: "PREFERENCE") }
        var title by remember { mutableStateOf(editingItem?.title ?: "") }
        var content by remember { mutableStateOf(editingItem?.content ?: "") }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingItem == null) "Save AI Memory" else "Edit Memory", color = ElectricCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PREFERENCE", "INSTRUCTION", "NOTE").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Details") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSaveMemory(editingItem?.id ?: 0L, category, title, content)
                        showEditor = false
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showEditor = false }) { Text("Cancel") }
            }
        )
    }
}
