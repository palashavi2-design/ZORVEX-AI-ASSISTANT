package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.ZorvexSettingsState
import com.example.tools.HubToolType
import com.example.ui.ToolsHubViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricCyan

@Composable
fun ToolsHubScreen(
    settings: ZorvexSettingsState,
    toolsViewModel: ToolsHubViewModel = viewModel()
) {
    val activeTool by toolsViewModel.activeTool.collectAsStateWithLifecycle()
    val isLoading by toolsViewModel.isLoading.collectAsStateWithLifecycle()
    val statusMessage by toolsViewModel.statusMessage.collectAsStateWithLifecycle()

    BackHandler(enabled = activeTool != null) {
        toolsViewModel.selectTool(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tools_hub_screen")
    ) {
        if (activeTool != null) {
            Surface(color = DeepNavy, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { toolsViewModel.selectTool(null) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Tools Hub", tint = ElectricCyan)
                    }
                    Text(
                        text = activeTool?.title.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricCyan)
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(color = ElectricCyan.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(statusMessage.orEmpty(), color = ElectricCyan, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { toolsViewModel.clearStatus() }) { Text("OK") }
                }
            }
        }

        when (activeTool) {
            null -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("ZORVEX Tools Hub", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Six standalone utility studios powered by Gemini, Android PdfRenderer/PdfDocument, ZXing, CameraX, and Voice AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(HubToolType.entries, key = { it.id }) { tool ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toolsViewModel.selectTool(tool) }
                            .testTag("tool_card_${tool.id.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = iconForTool(tool),
                                contentDescription = tool.title,
                                tint = ElectricCyan,
                                modifier = Modifier.size(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tool.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            HubToolType.CODE -> CodeStudioWorkspace(toolsViewModel, settings)
            HubToolType.PDF -> PdfStudioWorkspace(toolsViewModel, settings)
            HubToolType.QR -> QrStudioWorkspace(toolsViewModel)
            HubToolType.TRANSLATOR -> TranslatorWorkspace(toolsViewModel, settings)
            HubToolType.MATH -> MathSolverWorkspace(toolsViewModel, settings)
            HubToolType.STUDY -> StudyAssistantWorkspace(toolsViewModel, settings)
        }
    }
}

private fun iconForTool(tool: HubToolType): ImageVector = when (tool) {
    HubToolType.CODE -> Icons.Default.Code
    HubToolType.PDF -> Icons.Default.PictureAsPdf
    HubToolType.QR -> Icons.Default.QrCode2
    HubToolType.TRANSLATOR -> Icons.Default.Translate
    HubToolType.MATH -> Icons.Default.Calculate
    HubToolType.STUDY -> Icons.Default.School
}
