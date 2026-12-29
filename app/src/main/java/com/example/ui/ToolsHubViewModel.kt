package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.core.SupportedLanguage
import com.example.data.local.ToolHistoryEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.tools.CodeProjectPayload
import com.example.tools.HubToolType
import com.example.tools.StudyPackPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ToolsHubViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container
    val engine = container.toolsHubEngine

    private val _activeTool = MutableStateFlow<HubToolType?>(null)
    val activeTool: StateFlow<HubToolType?> = _activeTool.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Tool outputs
    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _codeProject = MutableStateFlow<CodeProjectPayload?>(null)
    val codeProject: StateFlow<CodeProjectPayload?> = _codeProject.asStateFlow()

    private val _pdfBitmap = MutableStateFlow<Bitmap?>(null)
    val pdfBitmap: StateFlow<Bitmap?> = _pdfBitmap.asStateFlow()

    private val _pdfPageCount = MutableStateFlow(0)
    val pdfPageCount: StateFlow<Int> = _pdfPageCount.asStateFlow()

    private val _pdfCurrentPage = MutableStateFlow(0)
    val pdfCurrentPage: StateFlow<Int> = _pdfCurrentPage.asStateFlow()

    private val _pdfUri = MutableStateFlow<Uri?>(null)
    val pdfUri: StateFlow<Uri?> = _pdfUri.asStateFlow()

    private val _pdfAiSummary = MutableStateFlow("")
    val pdfAiSummary: StateFlow<String> = _pdfAiSummary.asStateFlow()

    private val _lastExportedFile = MutableStateFlow<File?>(null)
    val lastExportedFile: StateFlow<File?> = _lastExportedFile.asStateFlow()

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _qrFile = MutableStateFlow<File?>(null)
    val qrFile: StateFlow<File?> = _qrFile.asStateFlow()

    private val _qrDecodedResult = MutableStateFlow("")
    val qrDecodedResult: StateFlow<String> = _qrDecodedResult.asStateFlow()

    private val _translatorOutput = MutableStateFlow("")
    val translatorOutput: StateFlow<String> = _translatorOutput.asStateFlow()

    private val _mathOutput = MutableStateFlow("")
    val mathOutput: StateFlow<String> = _mathOutput.asStateFlow()

    private val _studyPack = MutableStateFlow<StudyPackPayload?>(null)
    val studyPack: StateFlow<StudyPackPayload?> = _studyPack.asStateFlow()

    val codeHistory: StateFlow<List<ToolHistoryEntity>> = engine.observeHistory(HubToolType.CODE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val qrHistory: StateFlow<List<ToolHistoryEntity>> = engine.observeHistory(HubToolType.QR)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val translatorHistory: StateFlow<List<ToolHistoryEntity>> = engine.observeHistory(HubToolType.TRANSLATOR)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val mathHistory: StateFlow<List<ToolHistoryEntity>> = engine.observeHistory(HubToolType.MATH)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val studyHistory: StateFlow<List<ToolHistoryEntity>> = engine.observeHistory(HubToolType.STUDY)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTool(tool: HubToolType?) {
        _activeTool.value = tool
        _statusMessage.value = null
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    // 1. CODE STUDIO
    fun runCodeTask(language: String, action: String, input: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.runCodeAssistant(language, action, input, settings)
                .onSuccess { _codeOutput.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun generateCodeProject(language: String, goal: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.generateCodeProject(language, goal, settings)
                .onSuccess { _codeProject.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun exportProjectZip() {
        val files = _codeProject.value?.files ?: return
        viewModelScope.launch {
            engine.exportCodeProjectZip(files)
                .onSuccess { zip ->
                    engine.shareFile(zip, "application/zip")
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    // 2. PDF STUDIO
    fun openPdfUri(uri: Uri, page: Int = 0) {
        viewModelScope.launch {
            _isLoading.value = true
            _pdfUri.value = uri
            engine.renderPdfPage(uri, page)
                .onSuccess { (bmp, total) ->
                    _pdfBitmap.value = bmp
                    _pdfPageCount.value = total
                    _pdfCurrentPage.value = page.coerceIn(0, (total - 1).coerceAtLeast(0))
                }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun mergePdfUris(uris: List<Uri>) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.mergePdfs(uris)
                .onSuccess { f ->
                    _lastExportedFile.value = f
                    openPdfUri(Uri.fromFile(f), 0)
                    _statusMessage.value = "Merged ${uris.size} PDFs -> ${f.name}"
                }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun splitCurrentPdf(startPage: Int, endPage: Int) {
        val uri = _pdfUri.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            engine.splitPdf(uri, startPage, endPage)
                .onSuccess { f ->
                    _lastExportedFile.value = f
                    _statusMessage.value = "Split pages $startPage–$endPage -> ${f.name}"
                }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun compressCurrentPdf() {
        val uri = _pdfUri.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            engine.compressPdf(uri)
                .onSuccess { f ->
                    _lastExportedFile.value = f
                    _statusMessage.value = "Compressed PDF saved (${f.length() / 1024} KB)"
                }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun analyzeCurrentPdfPage(task: String, settings: ZorvexSettingsState) {
        val bmp = _pdfBitmap.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            engine.extractOrSummarizePdfPage(bmp, task, settings)
                .onSuccess { _pdfAiSummary.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    // 3. QR STUDIO
    fun generateQr(title: String, payload: String) {
        viewModelScope.launch {
            engine.generateQrBitmap(payload)
                .onSuccess { (bmp, file) ->
                    _qrBitmap.value = bmp
                    _qrFile.value = file
                    engine.saveQrHistory(title, payload)
                }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun decodeQrUri(uri: Uri) {
        viewModelScope.launch {
            engine.decodeQrFromUri(uri)
                .onSuccess { _qrDecodedResult.value = it }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    fun onLiveQrScanned(text: String) {
        if (text == _qrDecodedResult.value) return
        _qrDecodedResult.value = text
        viewModelScope.launch {
            engine.saveQrHistory("Camera Scan", text)
        }
    }

    fun saveQrToGallery(file: File) {
        viewModelScope.launch {
            engine.saveImageToGallery(file)
                .onSuccess { _statusMessage.value = it }
                .onFailure { _statusMessage.value = it.message }
        }
    }

    // 4. TRANSLATOR
    fun translateText(text: String, from: String, to: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.translateText(text, from, to, settings)
                .onSuccess { _translatorOutput.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun translateImageUri(uri: Uri, to: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.translateImageUri(uri, to, settings)
                .onSuccess { _translatorOutput.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun speakTranslation(text: String, targetLangLabel: String) {
        val lang = when {
            targetLangLabel.contains("Bengali", ignoreCase = true) -> SupportedLanguage.BENGALI
            targetLangLabel.contains("Hindi", ignoreCase = true) -> SupportedLanguage.HINDI
            else -> SupportedLanguage.ENGLISH
        }
        container.voiceEngine.speak(text, lang, 1.0f)
    }

    fun voiceInputForTranslator(onSpoken: (String) -> Unit) {
        container.voiceEngine.startListening(
            language = SupportedLanguage.ENGLISH,
            onResult = onSpoken,
            onError = { _statusMessage.value = it }
        )
    }

    // 5. MATH SOLVER
    fun solveMath(category: String, problem: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.solveMathText(category, problem, settings)
                .onSuccess { _mathOutput.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun solveMathImage(uri: Uri, category: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.solveMathImage(uri, category, settings)
                .onSuccess { _mathOutput.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }

    // 6. STUDY ASSISTANT
    fun generateStudyPack(topic: String, mode: String, studyLang: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _isLoading.value = true
            engine.generateStudyPack(topic, mode, studyLang, settings)
                .onSuccess { _studyPack.value = it }
                .onFailure { _statusMessage.value = it.message }
            _isLoading.value = false
        }
    }
}
