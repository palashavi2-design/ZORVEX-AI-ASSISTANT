package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.data.local.EditorProjectEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.editor.EditorAudioTrack
import com.example.editor.EditorCaptionSegment
import com.example.editor.EditorClip
import com.example.editor.EditorCropPreset
import com.example.editor.EditorExportConfig
import com.example.editor.EditorFilterPreset
import com.example.editor.EditorOverlayClip
import com.example.editor.EditorProjectSnapshot
import com.example.editor.EditorStickerItem
import com.example.editor.EditorTextItem
import com.example.editor.EditorToolTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface EditorExportState {
    data object Idle : EditorExportState
    data class Exporting(val progress: Float) : EditorExportState
    data class Completed(val file: File) : EditorExportState
    data class Error(val message: String) : EditorExportState
}

class EditingStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container
    private val engine = container.videoEditorEngine

    val savedProjects: StateFlow<List<EditorProjectEntity>> = engine.savedProjectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _project = MutableStateFlow(EditorProjectSnapshot())
    val project: StateFlow<EditorProjectSnapshot> = _project.asStateFlow()

    private val undoStack = mutableListOf<EditorProjectSnapshot>()
    private val redoStack = mutableListOf<EditorProjectSnapshot>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _activeToolTab = MutableStateFlow(EditorToolTab.EDIT)
    val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

    private val _timelineZoom = MutableStateFlow(1.0f)
    val timelineZoom: StateFlow<Float> = _timelineZoom.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _clipThumbnails = MutableStateFlow<Map<String, List<Bitmap>>>(emptyMap())
    val clipThumbnails: StateFlow<Map<String, List<Bitmap>>> = _clipThumbnails.asStateFlow()

    private val _exportState = MutableStateFlow<EditorExportState>(EditorExportState.Idle)
    val exportState: StateFlow<EditorExportState> = _exportState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _aiAssistantNotes = MutableStateFlow<String?>(null)
    val aiAssistantNotes: StateFlow<String?> = _aiAssistantNotes.asStateFlow()

    private val _isRecordingVoiceover = MutableStateFlow(false)
    val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

    private var exportJob: Job? = null

    private fun commitChange(transform: (EditorProjectSnapshot) -> EditorProjectSnapshot) {
        undoStack.add(_project.value)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
        _project.value = transform(_project.value)
        refreshUndoRedoFlags()
    }

    private fun refreshUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(_project.value)
        _project.value = undoStack.removeAt(undoStack.lastIndex)
        refreshUndoRedoFlags()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(_project.value)
        _project.value = redoStack.removeAt(redoStack.lastIndex)
        refreshUndoRedoFlags()
    }

    fun setToolTab(tab: EditorToolTab) {
        _activeToolTab.value = tab
    }

    fun setTimelineZoom(zoom: Float) {
        _timelineZoom.value = zoom.coerceIn(0.5f, 3.5f)
    }

    fun setPlayheadMs(ms: Long) {
        _playheadMs.value = ms.coerceIn(0L, _project.value.totalDurationMs)
    }

    fun stepFrame(deltaMs: Long) {
        setPlayheadMs(_playheadMs.value + deltaMs)
    }

    fun selectClip(id: String) {
        _selectedClipId.value = id
    }

    fun renameProject(newName: String) {
        commitChange { it.copy(name = newName.take(40)) }
    }

    fun addMediaUri(uri: Uri, label: String, isImage: Boolean) {
        viewModelScope.launch {
            val durMs = engine.probeDurationMs(uri, isImage)
            val clip = EditorClip(
                uriString = uri.toString(),
                label = label.ifBlank { if (isImage) "Image Clip" else "Video Clip" },
                isImage = isImage,
                sourceDurationMs = durMs,
                trimStartMs = 0L,
                trimEndMs = durMs
            )
            commitChange { snap ->
                snap.copy(clips = snap.clips + clip)
            }
            _selectedClipId.value = clip.id
            if (!isImage) {
                val thumbs = engine.extractTimelineThumbnails(uri, false, count = 5)
                if (thumbs.isNotEmpty()) {
                    _clipThumbnails.value = _clipThumbnails.value + (clip.id to thumbs)
                }
            }
            _statusMessage.value = "Added '${clip.label}' (${durMs / 1000f}s) to timeline."
        }
    }

    fun addAudioUri(uri: Uri, label: String) {
        viewModelScope.launch {
            val durMs = engine.probeDurationMs(uri, false)
            val bars = engine.extractAudioWaveform(uri)
            val track = EditorAudioTrack(
                uriString = uri.toString(),
                label = label.ifBlank { "Audio Track" },
                durationMs = durMs,
                waveformBars = bars
            )
            commitChange { snap -> snap.copy(audioTracks = snap.audioTracks + track) }
            _statusMessage.value = "Added audio track '${track.label}'."
        }
    }

    fun toggleVoiceoverRecording() {
        if (_isRecordingVoiceover.value) {
            val recorded = engine.stopVoiceoverRecording()
            _isRecordingVoiceover.value = false
            if (recorded != null) {
                addAudioUri(Uri.fromFile(recorded), "Voiceover")
            } else {
                _statusMessage.value = "Voiceover was too short to save."
            }
        } else {
            engine.startVoiceoverRecording().onSuccess {
                _isRecordingVoiceover.value = true
                _statusMessage.value = "Recording microphone voiceover..."
            }.onFailure { err ->
                _statusMessage.value = err.message
            }
        }
    }

    fun splitSelectedClipAtPlayhead() {
        val targetId = _selectedClipId.value ?: _project.value.clips.firstOrNull()?.id ?: return
        val clip = _project.value.clips.find { it.id == targetId } ?: return
        val mid = ((clip.trimStartMs + clip.trimEndMs) / 2L).coerceIn(clip.trimStartMs + 300L, clip.trimEndMs - 300L)
        if (clip.trimEndMs - clip.trimStartMs < 900L) {
            _statusMessage.value = "Clip is too short to split."
            return
        }
        val firstHalf = clip.copy(id = UUID.randomUUID().toString(), trimEndMs = mid, label = "${clip.label} (A)")
        val secondHalf = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = mid, label = "${clip.label} (B)")
        commitChange { snap ->
            val updated = snap.clips.flatMap { if (it.id == targetId) listOf(firstHalf, secondHalf) else listOf(it) }
            snap.copy(clips = updated)
        }
        _selectedClipId.value = firstHalf.id
    }

    fun duplicateSelectedClip() {
        val targetId = _selectedClipId.value ?: _project.value.clips.firstOrNull()?.id ?: return
        val clip = _project.value.clips.find { it.id == targetId } ?: return
        val dup = clip.copy(id = UUID.randomUUID().toString(), label = "${clip.label} Copy")
        commitChange { snap ->
            val updated = snap.clips.flatMap { if (it.id == targetId) listOf(it, dup) else listOf(it) }
            snap.copy(clips = updated)
        }
    }

    fun deleteSelectedClip() {
        val targetId = _selectedClipId.value ?: return
        commitChange { snap -> snap.copy(clips = snap.clips.filterNot { it.id == targetId }) }
        _selectedClipId.value = _project.value.clips.firstOrNull()?.id
    }

    fun moveSelectedClip(delta: Int) {
        val targetId = _selectedClipId.value ?: return
        val list = _project.value.clips.toMutableList()
        val idx = list.indexOfFirst { it.id == targetId }
        val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
        if (idx in list.indices && newIdx != idx) {
            val item = list.removeAt(idx)
            list.add(newIdx, item)
            commitChange { it.copy(clips = list) }
        }
    }

    fun updateSelectedClip(mutator: (EditorClip) -> EditorClip) {
        val targetId = _selectedClipId.value ?: _project.value.clips.firstOrNull()?.id ?: return
        commitChange { snap ->
            snap.copy(clips = snap.clips.map { if (it.id == targetId) mutator(it) else it })
        }
    }

    fun createFreezeFrameFromPlayhead() {
        val target = _selectedClipId.value?.let { id -> _project.value.clips.find { it.id == id } }
            ?: _project.value.clips.firstOrNull() ?: return
        val frozen = target.copy(
            id = UUID.randomUUID().toString(),
            label = "${target.label} Freeze",
            trimEndMs = (target.trimStartMs + 1500L).coerceAtMost(target.sourceDurationMs),
            speed = 0.5f
        )
        commitChange { snap -> snap.copy(clips = snap.clips + frozen) }
    }

    fun addTextOverlay(text: String, colorHex: Long = 0xFF00E5FF, is3d: Boolean = true) {
        if (text.isBlank()) return
        val start = _playheadMs.value
        val end = (start + 3500L).coerceAtMost(_project.value.totalDurationMs.coerceAtLeast(3500L))
        commitChange { snap ->
            snap.copy(
                textOverlays = snap.textOverlays + EditorTextItem(
                    text = text,
                    startMs = start,
                    endMs = end,
                    colorHex = colorHex,
                    is3dBevel = is3d
                )
            )
        }
    }

    fun removeTextOverlay(id: String) {
        commitChange { snap -> snap.copy(textOverlays = snap.textOverlays.filterNot { it.id == id }) }
    }

    fun addSticker(label: String) {
        commitChange { snap ->
            snap.copy(
                stickers = snap.stickers + EditorStickerItem(
                    label = label,
                    startMs = _playheadMs.value,
                    endMs = _playheadMs.value + 3000L
                )
            )
        }
    }

    fun addOverlayUri(uri: Uri, label: String) {
        commitChange { snap ->
            snap.copy(
                overlays = snap.overlays + EditorOverlayClip(uriString = uri.toString(), label = label)
            )
        }
    }

    fun toggleAudioNoiseReduction(trackId: String) {
        commitChange { snap ->
            snap.copy(
                audioTracks = snap.audioTracks.map {
                    if (it.id == trackId) it.copy(noiseReduced = !it.noiseReduced) else it
                }
            )
        }
    }

    fun setAudioTrackVolume(trackId: String, vol: Float) {
        commitChange { snap ->
            snap.copy(
                audioTracks = snap.audioTracks.map {
                    if (it.id == trackId) it.copy(volume = vol.coerceIn(0f, 1.5f)) else it
                }
            )
        }
    }

    fun runAiAutoEdit(settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _aiAssistantNotes.value = "Analyzing timeline clips with Gemini..."
            engine.runAiAutoEditSuggestions(_project.value, settings)
                .onSuccess { _aiAssistantNotes.value = it }
                .onFailure { _aiAssistantNotes.value = "AI Edit Error: ${it.message}" }
        }
    }

    fun generateAiCaptions(topicOrDialogue: String, settings: ZorvexSettingsState) {
        viewModelScope.launch {
            _aiAssistantNotes.value = "Generating timed captions in ${settings.language.displayName}..."
            engine.generateAiCaptions(
                scriptHint = topicOrDialogue.ifBlank { _project.value.name },
                targetDurationMs = _project.value.totalDurationMs,
                settings = settings
            ).onSuccess { segs ->
                commitChange { it.copy(captions = segs) }
                _aiAssistantNotes.value = "Generated ${segs.size} timed caption segments."
            }.onFailure { err ->
                _aiAssistantNotes.value = "Caption error: ${err.message}"
            }
        }
    }

    fun startExport(config: EditorExportConfig) {
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _exportState.value = EditorExportState.Exporting(0.02f)
            engine.exportToMp4(_project.value, config) { progress ->
                _exportState.value = EditorExportState.Exporting(progress)
            }.onSuccess { file ->
                _exportState.value = EditorExportState.Completed(file)
            }.onFailure { err ->
                _exportState.value = EditorExportState.Error(err.message ?: "Export failed.")
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _exportState.value = EditorExportState.Idle
    }

    fun resetExportState() {
        _exportState.value = EditorExportState.Idle
    }

    fun saveExportedToGallery(file: File) {
        viewModelScope.launch {
            val res = engine.saveMp4ToGallery(file)
            _statusMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { it.message ?: "Save failed" }
            )
        }
    }

    fun shareExportedFile(file: File) {
        engine.shareMp4(file)
    }

    fun saveProjectNow() {
        viewModelScope.launch {
            val id = engine.saveProjectBackup(_project.value)
            _project.value = _project.value.copy(projectId = id)
            _statusMessage.value = "Project backup saved locally."
        }
    }

    fun loadProjectBackup(entity: EditorProjectEntity) {
        val restored = engine.restoreProjectBackup(entity)
        if (restored != null) {
            undoStack.clear()
            redoStack.clear()
            refreshUndoRedoFlags()
            _project.value = restored
            _selectedClipId.value = restored.clips.firstOrNull()?.id
            _statusMessage.value = "Restored project '${restored.name}'."
        }
    }

    fun deleteProjectBackup(entity: EditorProjectEntity) {
        viewModelScope.launch { engine.deleteProjectBackup(entity) }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun getPreviewEffectsForSelected(): List<androidx.media3.common.Effect> {
        val clip = _selectedClipId.value?.let { id -> _project.value.clips.find { it.id == id } }
            ?: _project.value.clips.firstOrNull()
            ?: return emptyList()
        return engine.buildEffectsForClip(clip, _project.value).videoEffects
    }
}
