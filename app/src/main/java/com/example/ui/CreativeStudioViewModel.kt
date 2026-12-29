package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.creative.CreativeAspectRatio
import com.example.creative.CreativeQuality
import com.example.creative.CreativeStyle
import com.example.creative.ImageStudioMode
import com.example.creative.VideoStoryboardScene
import com.example.creative.VideoStudioMode
import com.example.data.local.CreativeAssetEntity
import com.example.data.preferences.ZorvexSettingsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface CreativeUiState {
    data object Idle : CreativeUiState
    data class Loading(val status: String, val progress: Float = 0f) : CreativeUiState
    data class ImageReady(val bitmap: Bitmap, val file: File) : CreativeUiState
    data class VideoReady(val file: File, val durationSec: Int) : CreativeUiState
    data class Error(val message: String) : CreativeUiState
}

class CreativeStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container
    private val engine = container.creativeStudioEngine

    val history: StateFlow<List<CreativeAssetEntity>> = engine.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _imageState = MutableStateFlow<CreativeUiState>(CreativeUiState.Idle)
    val imageState: StateFlow<CreativeUiState> = _imageState.asStateFlow()

    private val _videoState = MutableStateFlow<CreativeUiState>(CreativeUiState.Idle)
    val videoState: StateFlow<CreativeUiState> = _videoState.asStateFlow()

    private val _sourceBitmap = MutableStateFlow<Bitmap?>(null)
    val sourceBitmap: StateFlow<Bitmap?> = _sourceBitmap.asStateFlow()

    private val _storyboardScenes = MutableStateFlow<List<VideoStoryboardScene>>(emptyList())
    val storyboardScenes: StateFlow<List<VideoStoryboardScene>> = _storyboardScenes.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun setSourceUri(uri: Uri) {
        viewModelScope.launch {
            _sourceBitmap.value = engine.loadBitmapFromUri(uri)
        }
    }

    fun clearSourceBitmap() {
        _sourceBitmap.value = null
    }

    fun generateImage(
        prompt: String,
        mode: ImageStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        quality: CreativeQuality
    ) {
        viewModelScope.launch {
            _imageState.value = CreativeUiState.Loading("Synthesizing image with Gemini (${quality.label})...")
            val res = engine.generateOrEditImage(
                prompt = prompt,
                mode = mode,
                style = style,
                aspectRatio = aspectRatio,
                quality = quality,
                inputBitmap = _sourceBitmap.value
            )
            res.onSuccess { (bmp, file) ->
                _imageState.value = CreativeUiState.ImageReady(bmp, file)
            }.onFailure { err ->
                _imageState.value = CreativeUiState.Error(err.message ?: "Image synthesis failed.")
            }
        }
    }

    fun generateStoryboardAndVideo(
        prompt: String,
        mode: VideoStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        durationSec: Int,
        includeVoiceover: Boolean,
        settings: ZorvexSettingsState
    ) {
        viewModelScope.launch {
            try {
                _videoState.value = CreativeUiState.Loading("Planning $durationSec-second scene storyboard...", 0.08f)
                val planRes = engine.planVideoStoryboard(
                    prompt = prompt,
                    mode = mode,
                    style = style,
                    aspectRatio = aspectRatio,
                    totalDurationSec = durationSec,
                    settings = settings
                )
                val planned = planRes.getOrElse { err ->
                    _videoState.value = CreativeUiState.Error(err.message ?: "Storyboard planning failed.")
                    return@launch
                }
                _storyboardScenes.value = planned

                val total = planned.size.coerceAtLeast(1)
                val generated = planned.toMutableList()
                for (i in generated.indices) {
                    _videoState.value = CreativeUiState.Loading(
                        "Synthesizing scene ${i + 1}/$total (${generated[i].title})...",
                        0.15f + (i.toFloat() / total) * 0.55f
                    )
                    generated[i] = engine.generateSceneKeyframe(
                        scene = generated[i],
                        style = style,
                        aspectRatio = aspectRatio,
                        referenceBitmap = _sourceBitmap.value
                    )
                    _storyboardScenes.value = generated.toList()
                }

                if (mode == VideoStudioMode.THUMBNAIL) {
                    val thumbPath = generated.firstOrNull { it.imagePath.isNotBlank() }?.imagePath
                    if (thumbPath != null) {
                        _statusBanner.value = "Thumbnail keyframe ready below!"
                        _videoState.value = CreativeUiState.Idle
                        return@launch
                    }
                }

                val wav = if (includeVoiceover) {
                    _videoState.value = CreativeUiState.Loading("Synthesizing AI voiceover narration...", 0.74f)
                    engine.synthesizeNarrationWav(generated, settings.language)
                } else null

                _videoState.value = CreativeUiState.Loading("Assembling real MP4 via Media3 Transformer...", 0.80f)
                val mp4Res = engine.assembleScenesToMp4(
                    scenes = generated,
                    narrationWav = wav,
                    mode = mode,
                    style = style,
                    aspectRatio = aspectRatio,
                    prompt = prompt,
                    onProgress = { prog ->
                        _videoState.value = CreativeUiState.Loading(
                            "Encoding MP4 ${(prog * 100).toInt()}%...",
                            0.80f + prog * 0.20f
                        )
                    }
                )
                mp4Res.onSuccess { file ->
                    _videoState.value = CreativeUiState.VideoReady(file, generated.sumOf { it.durationSec })
                }.onFailure { err ->
                    _videoState.value = CreativeUiState.Error(err.message ?: "MP4 assembly failed.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _videoState.value = CreativeUiState.Error(e.localizedMessage ?: "Video workflow failed.")
            }
        }
    }

    fun regenerateSingleScene(
        sceneIndex: Int,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio
    ) {
        viewModelScope.launch {
            val current = _storyboardScenes.value.toMutableList()
            if (sceneIndex !in current.indices) return@launch
            _statusBanner.value = "Regenerating scene ${sceneIndex + 1}..."
            val updated = engine.generateSceneKeyframe(
                scene = current[sceneIndex],
                style = style,
                aspectRatio = aspectRatio,
                referenceBitmap = _sourceBitmap.value
            )
            current[sceneIndex] = updated
            _storyboardScenes.value = current
            _statusBanner.value = if (updated.errorMessage.isBlank()) {
                "Scene ${sceneIndex + 1} updated."
            } else {
                updated.errorMessage
            }
        }
    }

    fun reassembleStoryboardMp4(
        prompt: String,
        mode: VideoStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        includeVoiceover: Boolean,
        settings: ZorvexSettingsState
    ) {
        viewModelScope.launch {
            val current = _storyboardScenes.value
            if (current.isEmpty()) return@launch
            val wav = if (includeVoiceover) {
                _videoState.value = CreativeUiState.Loading("Synthesizing AI voiceover narration...", 0.35f)
                engine.synthesizeNarrationWav(current, settings.language)
            } else null
            _videoState.value = CreativeUiState.Loading("Re-encoding MP4 via Media3...", 0.55f)
            engine.assembleScenesToMp4(
                scenes = current,
                narrationWav = wav,
                mode = mode,
                style = style,
                aspectRatio = aspectRatio,
                prompt = prompt,
                onProgress = { prog ->
                    _videoState.value = CreativeUiState.Loading("Encoding MP4 ${(prog * 100).toInt()}%...", 0.55f + prog * 0.45f)
                }
            ).onSuccess { file ->
                _videoState.value = CreativeUiState.VideoReady(file, current.sumOf { it.durationSec })
            }.onFailure { err ->
                _videoState.value = CreativeUiState.Error(err.message ?: "MP4 assembly failed.")
            }
        }
    }

    fun saveImageToGallery(file: File) {
        viewModelScope.launch {
            val res = engine.exportImageToGallery(file)
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { it.message ?: "Save failed" }
            )
        }
    }

    fun saveVideoToGallery(file: File) {
        viewModelScope.launch {
            val res = engine.exportVideoToGallery(file)
            _statusBanner.value = res.fold(
                onSuccess = { it },
                onFailure = { it.message ?: "Save failed" }
            )
        }
    }

    fun shareFile(file: File, mime: String) {
        engine.shareMediaFile(file, mime)
    }

    fun deleteHistoryItem(item: CreativeAssetEntity) {
        viewModelScope.launch { engine.deleteHistoryAsset(item) }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
