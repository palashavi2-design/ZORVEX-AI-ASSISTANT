package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.PcCompanionEntity
import com.example.pccompanion.ApprovedPcCommand
import com.example.ui.AsyncTaskState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import java.security.MessageDigest

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcCompanionScreen(
    companions: List<PcCompanionEntity>,
    taskState: AsyncTaskState,
    onGeneratePairingCode: () -> String,
    onPairPc: (String, String, Int, String) -> Unit,
    onPingPc: (PcCompanionEntity) -> Unit,
    onSendText: (PcCompanionEntity, String) -> Unit,
    onSendFile: (PcCompanionEntity, Uri, String) -> Unit,
    onSendCommand: (PcCompanionEntity, ApprovedPcCommand) -> Unit,
    onDisconnect: (Long) -> Unit
) {
    val context = LocalContext.current
    var pcName by remember { mutableStateOf("Windows Workstation") }
    var pcHost by remember { mutableStateOf("192.168.1.100") }
    var pcPort by remember { mutableStateOf("8742") }
    var pairingCode by remember { mutableStateOf(onGeneratePairingCode()) }
    var textPayload by remember { mutableStateOf("") }
    var activeTarget by remember(companions) { mutableStateOf(companions.firstOrNull()) }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = activeTarget ?: companions.firstOrNull()
        if (uri != null && target != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            } ?: "transfer_file"
            onSendFile(target, uri, name)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Windows PC Companion Architecture", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pair over encrypted LAN token + pairing matrix. Only explicitly allowlisted commands can be sent (no arbitrary remote shell execution).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PairingMatrixCanvas(
                        seed = "$pairingCode|$pcHost:$pcPort",
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .padding(6.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Pairing Code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(pairingCode, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        OutlinedButton(onClick = { pairingCode = onGeneratePairingCode() }) {
                            Text("Rotate Code")
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pcName,
                    onValueChange = { pcName = it },
                    label = { Text("PC Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pcHost,
                        onValueChange = { pcHost = it },
                        label = { Text("LAN IP / Host") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pcPort,
                        onValueChange = { pcPort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onPairPc(pcName, pcHost, pcPort.toIntOrNull() ?: 8742, pairingCode) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pair & Verify Connection")
                }
            }
        }

        if (taskState is AsyncTaskState.Error) {
            item { Text(taskState.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium) }
        } else if (taskState is AsyncTaskState.Success) {
            item { Text(taskState.text, color = EmeraldPulse, style = MaterialTheme.typography.bodyMedium) }
        }

        items(companions, key = { it.id }) { comp ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(comp.deviceName, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Text(
                    "${comp.hostAddress}:${comp.port} • ${comp.statusSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (comp.isConnected) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onPingPc(comp) }, modifier = Modifier.weight(1f)) {
                        Text("Check Status")
                    }
                    OutlinedButton(onClick = { onDisconnect(comp.id) }, modifier = Modifier.weight(1f)) {
                        Text("Disconnect")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = textPayload,
                    onValueChange = { textPayload = it },
                    label = { Text("Send text or link to PC") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (textPayload.isNotBlank()) {
                                onSendText(comp, textPayload)
                                textPayload = ""
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Send Text")
                    }
                    FilledTonalButton(
                        onClick = {
                            activeTarget = comp
                            fileLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Send File")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Approved PC Commands:", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ApprovedPcCommand.entries.forEach { cmd ->
                        AssistChip(
                            onClick = { onSendCommand(comp, cmd) },
                            label = { Text(cmd.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PairingMatrixCanvas(seed: String, modifier: Modifier = Modifier) {
    val grid = remember(seed) {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        val size = 13
        Array(size) { r ->
            BooleanArray(size) { c ->
                val isCornerFinder = (r < 3 && c < 3) || (r < 3 && c >= size - 3) || (r >= size - 3 && c < 3)
                if (isCornerFinder) {
                    true
                } else {
                    val idx = (r * size + c) % digest.size
                    (digest[idx].toInt() and (1 shl (c % 8))) != 0
                }
            }
        }
    }
    Canvas(modifier = modifier) {
        val count = grid.size
        val cell = size.minDimension / count
        for (r in 0 until count) {
            for (c in 0 until count) {
                if (grid[r][c]) {
                    drawRect(
                        color = Color(0xFF040812),
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }
    }
}
