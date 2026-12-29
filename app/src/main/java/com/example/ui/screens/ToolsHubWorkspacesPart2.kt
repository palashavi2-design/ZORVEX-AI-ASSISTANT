package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.ToolsHubViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatorWorkspace(vm: ToolsHubViewModel, settings: ZorvexSettingsState) {
    val output by vm.translatorOutput.collectAsStateWithLifecycle()
    val history by vm.translatorHistory.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var sourceText by rememberSaveable { mutableStateOf("") }
    var fromLang by rememberSaveable { mutableStateOf("Auto-Detect") }
    var toLang by rememberSaveable { mutableStateOf("Bengali (বাংলা)") }

    val languages = listOf("English", "Bengali (বাংলা)", "Hindi (हिन्दी)", "Spanish", "French", "Arabic", "Japanese")

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.translateImageUri(uri, toLang, settings)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("translator_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Translator (EN / BN / HI + Global)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text("Translate To:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    languages.forEach { lang ->
                        FilterChip(selected = toLang == lang, onClick = { toLang = lang }, label = { Text(lang) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Enter text or use voice / photo OCR") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.translateText(sourceText, fromLang, toLang, settings) },
                        enabled = sourceText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.weight(1f)
                    ) { Text("Translate") }
                    FilledTonalButton(
                        onClick = { vm.voiceInputForTranslator { spoken -> sourceText = spoken } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Voice Input") }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Photo OCR Translate") }
            }
        }

        if (output.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Translation ($toLang)", color = EmeraldPulse, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(output, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.speakTranslation(output, toLang) }, modifier = Modifier.weight(1f)) { Text("Speak") }
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(output)) }, modifier = Modifier.weight(1f)) { Text("Copy") }
                        OutlinedButton(onClick = { vm.engine.shareText(output, "Translation") }, modifier = Modifier.weight(1f)) { Text("Share") }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("History (${history.size})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    history.take(5).forEach { h ->
                        Text("• ${h.title}: ${h.outputContent.take(64)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MathSolverWorkspace(vm: ToolsHubViewModel, settings: ZorvexSettingsState) {
    val output by vm.mathOutput.collectAsStateWithLifecycle()
    val history by vm.mathHistory.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var category by rememberSaveable { mutableStateOf("Algebra") }
    var equation by rememberSaveable { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.solveMathImage(uri, category, settings)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("math_solver_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Math Solver", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Arithmetic", "Algebra", "Geometry", "Trigonometry", "Calculus").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = equation,
                    onValueChange = { equation = it },
                    label = { Text("Enter equation, derivative, or word problem") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.solveMath(category, equation, settings) },
                        enabled = equation.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.weight(1f)
                    ) { Text("Solve Step-by-Step") }
                    FilledTonalButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Photo Math") }
                }
            }
        }

        if (output.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Step-by-Step Solution", color = EmeraldPulse, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(output)) }) { Text("Copy") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(output, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Solved History (${history.size})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    history.take(5).forEach { h ->
                        Text("• ${h.title}: ${h.inputSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAssistantWorkspace(vm: ToolsHubViewModel, settings: ZorvexSettingsState) {
    val pack by vm.studyPack.collectAsStateWithLifecycle()
    val history by vm.studyHistory.collectAsStateWithLifecycle()

    var topic by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("Full Study Pack") }
    var studyLang by rememberSaveable { mutableStateOf("English") }
    var flippedIndices by remember { mutableStateOf(setOf<Int>()) }
    var quizAnswers by remember { mutableStateOf(mapOf<Int, Int>()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("study_assistant_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("AI Study Assistant", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("English", "Bengali", "Hindi").forEach { l ->
                        FilterChip(selected = studyLang == l, onClick = { studyLang = l }, label = { Text(l) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Full Study Pack", "Revision Notes", "Exam Quiz", "Study Planner").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Enter subject, chapter, or syllabus topic") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        flippedIndices = emptySet()
                        quizAnswers = emptyMap()
                        vm.generateStudyPack(topic, mode, studyLang, settings)
                    },
                    enabled = topic.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Generate Notes, Flashcards & Quiz") }
            }
        }

        pack?.let { p ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Revision Notes & Chapter Summary", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { vm.engine.shareText(p.notesMarkdown, "Study Notes") }) { Text("Export") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(p.notesMarkdown, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (p.flashcards.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Flashcards (Tap to Flip)", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        p.flashcards.forEachIndexed { idx, card ->
                            val flipped = idx in flippedIndices
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        flippedIndices = if (flipped) flippedIndices - idx else flippedIndices + idx
                                    },
                                borderColor = if (flipped) EmeraldPulse else ElectricCyan
                            ) {
                                Text(if (flipped) "Answer: ${card.back}" else "Q${idx + 1}: ${card.front}", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            if (p.quiz.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Interactive Practice Quiz", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        p.quiz.forEachIndexed { qIdx, q ->
                            Text("Q${qIdx + 1}. ${q.question}", fontWeight = FontWeight.SemiBold)
                            val chosen = quizAnswers[qIdx]
                            q.options.forEachIndexed { oIdx, opt ->
                                val isChosen = chosen == oIdx
                                val isCorrect = oIdx == q.correctIndex
                                OutlinedButton(
                                    onClick = { quizAnswers = quizAnswers + (qIdx to oIdx) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = opt,
                                        color = when {
                                            chosen != null && isCorrect -> EmeraldPulse
                                            isChosen && !isCorrect -> CrimsonAlert
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                            if (chosen != null) {
                                Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            if (p.studyPlan.isNotBlank()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Study Planner", color = EmeraldPulse, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(p.studyPlan, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Saved Study Packs (${history.size})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    history.take(4).forEach { h -> Text("• ${h.title}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
