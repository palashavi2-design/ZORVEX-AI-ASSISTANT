package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.data.local.DocumentRecordEntity
import com.example.data.local.NotificationRecordEntity
import com.example.data.local.PcCompanionEntity
import com.example.data.local.SecurityAuditEntity
import com.example.data.local.SmartHomeDeviceEntity
import com.example.data.local.SmartHomeIntegrationEntity
import com.example.memory.DecryptedMemoryItem
import com.example.pccompanion.ApprovedPcCommand
import com.example.services.ZorvexScreenCaptureService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "FeatureViewModels"

sealed interface AsyncTaskState {
    data object Idle : AsyncTaskState
    data class Loading(val status: String) : AsyncTaskState
    data class Streaming(val text: String) : AsyncTaskState
    data class Success(val text: String) : AsyncTaskState
    data class Error(val message: String) : AsyncTaskState
}

class VisionDocumentsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container

    private val _selectedBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedBitmap: StateFlow<Bitmap?> = _selectedBitmap.asStateFlow()

    private val _visionState = MutableStateFlow<AsyncTaskState>(AsyncTaskState.Idle)
    val visionState: StateFlow<AsyncTaskState> = _visionState.asStateFlow()

    val documents: StateFlow<List<DocumentRecordEntity>> = container.documentProcessor.documentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDocument = MutableStateFlow<DocumentRecordEntity?>(null)
    val selectedDocument: StateFlow<DocumentRecordEntity?> = _selectedDocument.asStateFlow()

    private val _docState = MutableStateFlow<AsyncTaskState>(AsyncTaskState.Idle)
    val docState: StateFlow<AsyncTaskState> = _docState.asStateFlow()

    val screenCaptureActive: StateFlow<Boolean> = ZorvexScreenCaptureService.isCapturing
    val capturedScreenshot: StateFlow<Bitmap?> = ZorvexScreenCaptureService.capturedScreenshot

    fun setBitmap(bitmap: Bitmap) {
        _selectedBitmap.value = container.visionRepository.scaleBitmap(bitmap)
        _visionState.value = AsyncTaskState.Idle
    }

    fun loadImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = container.visionRepository.loadScaledBitmap(uri)
            if (bmp != null) {
                _selectedBitmap.value = bmp
                _visionState.value = AsyncTaskState.Idle
            } else {
                _visionState.value = AsyncTaskState.Error("Failed to load selected image.")
            }
        }
    }

    fun analyzeCurrentImage(prompt: String) {
        val bmp = _selectedBitmap.value ?: return
        viewModelScope.launch {
            _visionState.value = AsyncTaskState.Loading("Analyzing visual frame...")
            try {
                val cfg = container.preferences.settingsFlow.first()
                val text = container.visionRepository.analyzeImage(bmp, prompt, cfg) { partial ->
                    _visionState.value = AsyncTaskState.Streaming(partial)
                }
                _visionState.value = AsyncTaskState.Success(text.ifBlank { "Analysis complete." })
            } catch (e: TimeoutCancellationException) {
                _visionState.value = AsyncTaskState.Error("Vision request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision error", e)
                _visionState.value = AsyncTaskState.Error(e.localizedMessage ?: "Vision analysis failed.")
            }
        }
    }

    fun importDocument(uri: Uri) {
        viewModelScope.launch {
            _docState.value = AsyncTaskState.Loading("Importing document...")
            try {
                val cfg = container.preferences.settingsFlow.first()
                val res = container.documentProcessor.importAndAnalyzeDocument(uri, cfg) { progress ->
                    _docState.value = AsyncTaskState.Loading(progress)
                }
                res.onSuccess { record ->
                    _selectedDocument.value = record
                    _docState.value = AsyncTaskState.Success("Imported '${record.title}' (${record.pageCount} page(s)).")
                }.onFailure { err ->
                    _docState.value = AsyncTaskState.Error(err.localizedMessage ?: "Document import failed.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _docState.value = AsyncTaskState.Error(e.localizedMessage ?: "Document import failed.")
            }
        }
    }

    fun selectDocument(doc: DocumentRecordEntity) {
        _selectedDocument.value = doc
        _docState.value = AsyncTaskState.Idle
    }

    fun askDocumentQuestion(question: String) {
        val doc = _selectedDocument.value ?: return
        if (question.isBlank()) return
        viewModelScope.launch {
            _docState.value = AsyncTaskState.Loading("Querying document...")
            try {
                val cfg = container.preferences.settingsFlow.first()
                val answer = container.documentProcessor.askQuestionAboutDocument(doc, question, cfg) { partial ->
                    _docState.value = AsyncTaskState.Streaming(partial)
                }
                _docState.value = AsyncTaskState.Success(answer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _docState.value = AsyncTaskState.Error(e.localizedMessage ?: "Document Q&A failed.")
            }
        }
    }

    fun deleteDocument(id: Long) {
        viewModelScope.launch {
            container.documentProcessor.deleteDocument(id)
            if (_selectedDocument.value?.id == id) _selectedDocument.value = null
        }
    }
}

class IntegrationsSecurityViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container

    val notifications: StateFlow<List<NotificationRecordEntity>> =
        container.notificationAssistant.notificationsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<DecryptedMemoryItem>> =
        container.memoryManager.memoriesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smartHomeIntegration: StateFlow<SmartHomeIntegrationEntity?> =
        container.smartHomeEngine.integrationFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val smartHomeDevices: StateFlow<List<SmartHomeDeviceEntity>> =
        container.smartHomeEngine.devicesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pcCompanions: StateFlow<List<PcCompanionEntity>> =
        container.pcCompanionEngine.companionsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val securityAudits: StateFlow<List<SecurityAuditEntity>> =
        container.database.securityAuditDao().observeAudits()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _taskState = MutableStateFlow<AsyncTaskState>(AsyncTaskState.Idle)
    val taskState: StateFlow<AsyncTaskState> = _taskState.asStateFlow()

    private val _notifSummary = MutableStateFlow("")
    val notifSummary: StateFlow<String> = _notifSummary.asStateFlow()

    fun summarizeNotifications() {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Summarizing safe notifications...")
            try {
                val cfg = container.preferences.settingsFlow.first()
                val summary = container.notificationAssistant.summarizeSafeNotifications(cfg)
                _notifSummary.value = summary
                _taskState.value = AsyncTaskState.Success(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _taskState.value = AsyncTaskState.Error(e.localizedMessage ?: "Summary failed.")
            }
        }
    }

    fun clearNotifications() {
        viewModelScope.launch {
            container.notificationAssistant.clearHistory()
            _notifSummary.value = ""
        }
    }

    fun togglePackageFilter(pkg: String) {
        viewModelScope.launch {
            container.preferences.toggleFilteredNotificationPackage(pkg)
        }
    }

    // Memory
    fun saveMemory(id: Long = 0, category: String, title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            container.memoryManager.saveMemory(id, category, title, content)
            _taskState.value = AsyncTaskState.Success("Memory encrypted and saved locally.")
        }
    }

    fun deleteMemory(id: Long) = viewModelScope.launch { container.memoryManager.deleteMemory(id) }
    fun clearAllMemories() = viewModelScope.launch { container.memoryManager.clearAllMemories() }

    // Smart Home
    fun connectHomeAssistant(name: String, url: String, token: String) {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Connecting to Home Assistant...")
            val res = container.smartHomeEngine.connectHomeAssistant(name, url, token)
            _taskState.value = res.fold(
                onSuccess = { count -> AsyncTaskState.Success("Connected! Synced $count supported devices.") },
                onFailure = { err -> AsyncTaskState.Error(err.localizedMessage ?: "Connection failed.") }
            )
        }
    }

    fun refreshSmartHome() {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Refreshing device states...")
            val res = container.smartHomeEngine.refreshStates()
            _taskState.value = res.fold(
                onSuccess = { count -> AsyncTaskState.Success("Synced $count devices.") },
                onFailure = { err -> AsyncTaskState.Error(err.localizedMessage ?: "Refresh failed.") }
            )
        }
    }

    fun controlSmartHomeDevice(device: SmartHomeDeviceEntity, turnOn: Boolean) {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Updating ${device.friendlyName}...")
            val res = container.smartHomeEngine.controlEntity(device.entityId, device.domain, turnOn)
            _taskState.value = res.fold(
                onSuccess = { msg -> AsyncTaskState.Success(msg) },
                onFailure = { err -> AsyncTaskState.Error(err.localizedMessage ?: "Control failed.") }
            )
        }
    }

    fun disconnectSmartHome() = viewModelScope.launch { container.smartHomeEngine.disconnectAll() }

    // PC Companion
    fun generatePairingCode(): String = container.pcCompanionEngine.generatePairingCode()

    fun pairPc(name: String, host: String, port: Int, code: String) {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Pairing with $host:$port...")
            val res = container.pcCompanionEngine.pairCompanion(name, host, port, code, code)
            _taskState.value = res.fold(
                onSuccess = { comp -> AsyncTaskState.Success("${comp.deviceName}: ${comp.statusSummary}") },
                onFailure = { err -> AsyncTaskState.Error(err.localizedMessage ?: "Pairing failed.") }
            )
        }
    }

    fun pingPc(companion: PcCompanionEntity) {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Pinging ${companion.deviceName}...")
            val res = container.pcCompanionEngine.pingCompanion(companion)
            _taskState.value = res.fold(
                onSuccess = { msg -> AsyncTaskState.Success(msg) },
                onFailure = { err -> AsyncTaskState.Error(err.localizedMessage ?: "Ping failed.") }
            )
        }
    }

    fun sendPcText(companion: PcCompanionEntity, text: String) {
        viewModelScope.launch {
            val res = container.pcCompanionEngine.sendText(companion, text)
            _taskState.value = res.fold(
                onSuccess = { AsyncTaskState.Success(it) },
                onFailure = { AsyncTaskState.Error(it.localizedMessage ?: "Send failed.") }
            )
        }
    }

    fun sendPcFile(companion: PcCompanionEntity, uri: Uri, name: String) {
        viewModelScope.launch {
            _taskState.value = AsyncTaskState.Loading("Transferring $name...")
            val res = container.pcCompanionEngine.sendSelectedFile(companion, uri, name)
            _taskState.value = res.fold(
                onSuccess = { AsyncTaskState.Success(it) },
                onFailure = { AsyncTaskState.Error(it.localizedMessage ?: "Transfer failed.") }
            )
        }
    }

    fun sendPcCommand(companion: PcCompanionEntity, command: ApprovedPcCommand) {
        viewModelScope.launch {
            val res = container.pcCompanionEngine.sendApprovedCommand(companion, command)
            _taskState.value = res.fold(
                onSuccess = { AsyncTaskState.Success(it) },
                onFailure = { AsyncTaskState.Error(it.localizedMessage ?: "Command failed.") }
            )
        }
    }

    fun disconnectPc(id: Long) = viewModelScope.launch { container.pcCompanionEngine.disconnect(id) }

    fun disconnectAllDevices() {
        viewModelScope.launch {
            container.smartHomeEngine.disconnectAll()
            container.pcCompanionEngine.disconnectAll()
            container.database.securityAuditDao().insertAudit(
                SecurityAuditEntity(
                    eventType = "DISCONNECT_ALL",
                    description = "Disconnected all Smart Home and PC Companion integrations",
                    riskLevel = "MEDIUM"
                )
            )
            _taskState.value = AsyncTaskState.Success("All connected devices disconnected.")
        }
    }

    fun isKeystoreActive(): Boolean = container.cryptoManager.isHardwareKeystoreAvailable()
    fun clearTaskState() { _taskState.value = AsyncTaskState.Idle }
}
