package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DocumentRecordEntity
import com.example.ui.AsyncTaskState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentsScreen(
    documents: List<DocumentRecordEntity>,
    selectedDocument: DocumentRecordEntity?,
    docState: AsyncTaskState,
    onImportUri: (Uri) -> Unit,
    onSelectDocument: (DocumentRecordEntity) -> Unit,
    onAskQuestion: (String) -> Unit,
    onDeleteDocument: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var questionText by remember { mutableStateOf("") }

    val docPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("PDF & Document Workspace", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Import PDFs, TXT files, or document images via Storage Access Framework for OCR, summaries, and Q&A.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        docPickerLauncher.launch(arrayOf("application/pdf", "text/plain", "image/*"))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("documents_import_btn")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import PDF / TXT / Image")
                }
            }
        }

        when (docState) {
            is AsyncTaskState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan)
                        Text(docState.status, color = ElectricCyan)
                    }
                }
            }
            is AsyncTaskState.Streaming -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Document Answer", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        Text(docState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AsyncTaskState.Success -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Result", style = MaterialTheme.typography.labelLarge, color = EmeraldPulse)
                        Spacer(Modifier.height(6.dp))
                        Text(docState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AsyncTaskState.Error -> {
                item {
                    Text(docState.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                }
            }
            AsyncTaskState.Idle -> {}
        }

        if (selectedDocument != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricCyan.copy(alpha = 0.55f)) {
                    Text(selectedDocument.title, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Text("${selectedDocument.pageCount} page(s) • ${selectedDocument.mimeType}", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("Summary", style = MaterialTheme.typography.labelLarge)
                    Text(selectedDocument.summary, style = MaterialTheme.typography.bodyMedium)
                    if (selectedDocument.keyPoints.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Important Points", style = MaterialTheme.typography.labelLarge)
                        Text(selectedDocument.keyPoints, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { onAskQuestion("Explain the hardest concepts or technical paragraphs in simple terms.") },
                            label = { Text("Explain Difficult Parts") }
                        )
                        AssistChip(
                            onClick = { onAskQuestion("List action items and deadlines from this document.") },
                            label = { Text("Action Items") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = questionText,
                            onValueChange = { questionText = it },
                            placeholder = { Text("Ask anything about this document...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (questionText.isNotBlank()) {
                                    onAskQuestion(questionText)
                                    questionText = ""
                                }
                            }
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Ask document question", tint = ElectricCyan)
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search document history & contents") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val matchingDocs = documents.filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.extractedText.contains(searchQuery, ignoreCase = true)
        }

        items(matchingDocs, key = { it.id }) { doc ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectDocument(doc) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(doc.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            doc.summary.take(110),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteDocument(doc.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = CrimsonAlert)
                    }
                }
            }
        }
    }
}
