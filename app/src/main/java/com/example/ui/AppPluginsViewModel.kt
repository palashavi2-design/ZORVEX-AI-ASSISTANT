package com.example.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZorvexApplication
import com.example.data.local.ToolHistoryEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.plugins.AppPluginTargetStatus
import com.example.plugins.PluginActionCategory
import com.example.plugins.YouTubeAppPlugin
import com.example.plugins.YouTubeAuthState
import com.example.plugins.YouTubeCaptionTrack
import com.example.plugins.YouTubeChannelInfo
import com.example.plugins.YouTubeUnauthorizedException
import com.example.plugins.YouTubeVideoDetails
import com.example.plugins.YouTubeVideoUpdateSpec
import com.example.plugins.YouTubeVideoUploadSpec
import com.example.plugins.ZorvexAppPlugin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppPluginsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ZorvexApplication).container
    private val registry = container.appPluginRegistry
    private val ytPlugin = registry.youTubePlugin
    private val oauthManager = container.youTubeOAuthManager
    private val apiClient = container.youTubeDataApiClient

    val registeredPlugins: List<ZorvexAppPlugin> = registry.plugins

    val history: StateFlow<List<ToolHistoryEntity>> = ytPlugin.activityHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authState: StateFlow<YouTubeAuthState> = oauthManager.authState

    private val _targetStatus = MutableStateFlow(ytPlugin.inspectTargetStatus())
    val targetStatus: StateFlow<AppPluginTargetStatus> = _targetStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _aiCreatorLoading = MutableStateFlow(false)
    val aiCreatorLoading: StateFlow<Boolean> = _aiCreatorLoading.asStateFlow()

    private val _aiCreatorOutput = MutableStateFlow("")
    val aiCreatorOutput: StateFlow<String> = _aiCreatorOutput.asStateFlow()

    private val _studioLoading = MutableStateFlow(false)
    val studioLoading: StateFlow<Boolean> = _studioLoading.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _channelInfo = MutableStateFlow<YouTubeChannelInfo?>(null)
    val channelInfo: StateFlow<YouTubeChannelInfo?> = _channelInfo.asStateFlow()

    private val _myVideos = MutableStateFlow<List<YouTubeVideoDetails>>(emptyList())
    val myVideos: StateFlow<List<YouTubeVideoDetails>> = _myVideos.asStateFlow()

    private val _selectedVideo = MutableStateFlow<YouTubeVideoDetails?>(null)
    val selectedVideo: StateFlow<YouTubeVideoDetails?> = _selectedVideo.asStateFlow()

    private val _captions = MutableStateFlow<List<YouTubeCaptionTrack>>(emptyList())
    val captions: StateFlow<List<YouTubeCaptionTrack>> = _captions.asStateFlow()

    private val _downloadedCaptionText = MutableStateFlow("")
    val downloadedCaptionText: StateFlow<String> = _downloadedCaptionText.asStateFlow()

    fun refreshPluginStatus() {
        _targetStatus.value = ytPlugin.inspectTargetStatus()
    }

    fun connectYouTubeOAuth(
        activity: Activity?,
        consentLauncher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        if (activity == null) {
            _statusBanner.value = "Activity unavailable to open OAuth consent."
            return
        }
        oauthManager.requestYouTubeFullAuthorization(
            activity = activity,
            consentLauncher = consentLauncher,
            onAuthorized = {
                _statusBanner.value = "YouTube Full Access connected."
                loadMyChannelAndVideos()
            },
            onError = { _statusBanner.value = it }
        )
    }

    fun handleConsentResult(data: Intent?) {
        oauthManager.handleConsentActivityResult(
            data = data,
            onAuthorized = {
                _statusBanner.value = "YouTube Full Access authorized."
                loadMyChannelAndVideos()
            },
            onError = { _statusBanner.value = it }
        )
    }

    fun disconnectYouTubeOAuth() {
        viewModelScope.launch {
            oauthManager.clearSessionToken()
            _channelInfo.value = null
            _myVideos.value = emptyList()
            _selectedVideo.value = null
            _captions.value = emptyList()
            _statusBanner.value = "Disconnected YouTube Studio OAuth session."
        }
    }

    fun loadMyChannelAndVideos() {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.fetchMyChannelAndVideos(token)
                .onSuccess { (channel, videos) ->
                    _channelInfo.value = channel
                    _myVideos.value = videos
                    if (_selectedVideo.value == null && videos.isNotEmpty()) {
                        _selectedVideo.value = videos.first()
                    }
                    _statusBanner.value = "Loaded '${channel.title}' (${videos.size} recent videos)."
                }
                .onFailure { handleApiError(it, "Failed to load channel & videos") }
            _studioLoading.value = false
        }
    }

    fun loadVideoByUrlOrId(urlOrId: String) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        val videoId = YouTubeAppPlugin.extractYouTubeVideoId(urlOrId) ?: urlOrId.trim()
        if (videoId.isBlank()) {
            _statusBanner.value = "Enter a valid YouTube Video ID or URL."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.fetchVideosByIds(token, listOf(videoId))
                .onSuccess { list ->
                    val found = list.firstOrNull()
                    if (found != null) {
                        _selectedVideo.value = found
                        loadCaptions(found.videoId)
                        _statusBanner.value = "Loaded '${found.title}' for full editing."
                    } else {
                        _statusBanner.value = "Video '$videoId' was not found."
                    }
                }
                .onFailure { handleApiError(it, "Failed to load video") }
            _studioLoading.value = false
        }
    }

    fun selectVideoForEditing(video: YouTubeVideoDetails) {
        _selectedVideo.value = video
        loadCaptions(video.videoId)
    }

    fun uploadVideo(
        videoUri: Uri,
        spec: YouTubeVideoUploadSpec,
        thumbnailUri: Uri?
    ) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access before uploading."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            _uploadProgress.value = 0.02f
            apiClient.uploadVideoResumable(
                accessToken = token,
                videoUri = videoUri,
                spec = spec,
                thumbnailUri = thumbnailUri,
                onProgress = { pct -> _uploadProgress.value = pct }
            ).onSuccess { uploaded ->
                _selectedVideo.value = uploaded
                _myVideos.value = listOf(uploaded) + _myVideos.value
                ytPlugin.logStudioEvent(
                    "Uploaded Video",
                    uploaded.videoId,
                    "'${uploaded.title}' (${uploaded.privacyStatus}, ${uploaded.tags.size} tags)"
                )
                _statusBanner.value = "Uploaded '${uploaded.title}' (ID: ${uploaded.videoId})."
            }.onFailure {
                handleApiError(it, "Video upload failed")
            }
            _uploadProgress.value = null
            _studioLoading.value = false
        }
    }

    fun updateVideo(spec: YouTubeVideoUpdateSpec) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.updateVideoMetadataAndSettings(token, spec)
                .onSuccess { updated ->
                    _selectedVideo.value = updated
                    _myVideos.value = _myVideos.value.map {
                        if (it.videoId == updated.videoId) updated else it
                    }
                    ytPlugin.logStudioEvent(
                        "Updated Video & Settings",
                        updated.videoId,
                        "Title='${updated.title}', Privacy=${updated.privacyStatus}, Tags=${updated.tags.size}, Kids=${updated.madeForKids}"
                    )
                    _statusBanner.value = "Saved metadata & settings for '${updated.title}'."
                }
                .onFailure { handleApiError(it, "Failed to update video") }
            _studioLoading.value = false
        }
    }

    fun updateThumbnail(videoId: String, imageUri: Uri) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.setThumbnail(token, videoId, imageUri)
                .onSuccess { msg ->
                    ytPlugin.logStudioEvent("Thumbnail Updated", videoId, msg)
                    _statusBanner.value = "Custom thumbnail updated for $videoId."
                    loadVideoByUrlOrId(videoId)
                }
                .onFailure { handleApiError(it, "Thumbnail upload failed") }
            _studioLoading.value = false
        }
    }

    fun deleteVideo(videoId: String) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.deleteVideo(token, videoId)
                .onSuccess {
                    _myVideos.value = _myVideos.value.filterNot { it.videoId == videoId }
                    if (_selectedVideo.value?.videoId == videoId) {
                        _selectedVideo.value = _myVideos.value.firstOrNull()
                    }
                    ytPlugin.logStudioEvent("Deleted Video", videoId, "Removed video $videoId from channel")
                    _statusBanner.value = "Deleted video $videoId."
                }
                .onFailure { handleApiError(it, "Delete video failed") }
            _studioLoading.value = false
        }
    }

    fun loadCaptions(videoId: String) {
        val token = oauthManager.currentAccessToken() ?: return
        val cleanId = YouTubeAppPlugin.extractYouTubeVideoId(videoId) ?: videoId.trim()
        if (cleanId.isBlank()) return
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.listCaptions(token, cleanId)
                .onSuccess { _captions.value = it }
                .onFailure { handleApiError(it, "Failed to load captions") }
            _studioLoading.value = false
        }
    }

    fun uploadCaption(
        videoId: String,
        language: String,
        name: String,
        isDraft: Boolean,
        content: String
    ) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        val cleanId = YouTubeAppPlugin.extractYouTubeVideoId(videoId) ?: videoId.trim()
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.uploadCaption(token, cleanId, language, name, isDraft, content)
                .onSuccess { track ->
                    _captions.value = _captions.value + track
                    ytPlugin.logStudioEvent("Uploaded Caption", "$cleanId (${track.language})", "Track '${track.name}'")
                    _statusBanner.value = "Uploaded caption track '${track.name}' (${track.language})."
                }
                .onFailure { handleApiError(it, "Caption upload failed") }
            _studioLoading.value = false
        }
    }

    fun updateCaption(
        captionId: String,
        videoId: String,
        language: String,
        name: String,
        isDraft: Boolean,
        newContent: String?
    ) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.updateCaption(token, captionId, videoId, language, name, isDraft, newContent)
                .onSuccess { updated ->
                    _captions.value = _captions.value.map {
                        if (it.captionId == updated.captionId) updated else it
                    }
                    ytPlugin.logStudioEvent("Updated Caption", "$videoId ($language)", "Updated track '${updated.name}'")
                    _statusBanner.value = "Updated caption track '${updated.name}'."
                }
                .onFailure { handleApiError(it, "Caption update failed") }
            _studioLoading.value = false
        }
    }

    fun downloadCaption(captionId: String) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.downloadCaption(token, captionId)
                .onSuccess { srt ->
                    _downloadedCaptionText.value = srt
                    _statusBanner.value = "Downloaded caption transcript (${srt.length} chars) into editor."
                }
                .onFailure { handleApiError(it, "Caption download failed") }
            _studioLoading.value = false
        }
    }

    fun deleteCaption(captionId: String) {
        val token = oauthManager.currentAccessToken() ?: run {
            _statusBanner.value = "Connect YouTube Full Access first."
            return
        }
        viewModelScope.launch {
            _studioLoading.value = true
            apiClient.deleteCaption(token, captionId)
                .onSuccess {
                    _captions.value = _captions.value.filterNot { it.captionId == captionId }
                    ytPlugin.logStudioEvent("Deleted Caption", captionId, "Deleted caption track $captionId")
                    _statusBanner.value = "Deleted caption track."
                }
                .onFailure { handleApiError(it, "Caption deletion failed") }
            _studioLoading.value = false
        }
    }

    fun generateAiSeoForDraft(
        topic: String,
        settings: ZorvexSettingsState,
        onReady: (String, String, String) -> Unit
    ) {
        if (topic.isBlank()) {
            _statusBanner.value = "Enter a video topic or rough title first so AI can generate SEO metadata."
            return
        }
        viewModelScope.launch {
            _aiCreatorLoading.value = true
            ytPlugin.generateSeoDraft(container.geminiAiEngine, topic, settings)
                .onSuccess { (title, desc, tags) ->
                    onReady(title, desc, tags.joinToString(", "))
                    _statusBanner.value = "AI filled Title, Description & ${tags.size} Tags."
                }
                .onFailure { _statusBanner.value = it.message ?: "AI SEO generation failed." }
            _aiCreatorLoading.value = false
        }
    }

    fun generateAiSrtCaptions(
        topicOrScript: String,
        languageCode: String,
        settings: ZorvexSettingsState,
        onReady: (String) -> Unit
    ) {
        if (topicOrScript.isBlank()) {
            _statusBanner.value = "Provide a spoken script or topic to generate .SRT captions."
            return
        }
        viewModelScope.launch {
            _aiCreatorLoading.value = true
            ytPlugin.generateSrtCaptions(container.geminiAiEngine, topicOrScript, languageCode, settings)
                .onSuccess { srt ->
                    onReady(srt)
                    _statusBanner.value = "AI generated .SRT captions."
                }
                .onFailure { _statusBanner.value = it.message ?: "AI caption generation failed." }
            _aiCreatorLoading.value = false
        }
    }

    fun readCaptionTextFromUri(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
            _statusBanner.value = e.localizedMessage ?: "Failed to read caption file."
            null
        }
    }

    fun executeYouTubeAction(
        action: PluginActionCategory,
        queryOrUrl: String,
        pluginEnabled: Boolean
    ) {
        if (!pluginEnabled) {
            _statusBanner.value = "Enable the YouTube Plugin toggle first."
            return
        }
        viewModelScope.launch {
            val res = ytPlugin.executeAction(action, queryOrUrl)
            _statusBanner.value = res.summary
            refreshPluginStatus()
        }
    }

    fun runYouTubeAiAssist(
        mode: String,
        topicOrUrl: String,
        settings: ZorvexSettingsState
    ) {
        if (topicOrUrl.isBlank()) return
        viewModelScope.launch {
            _aiCreatorLoading.value = true
            ytPlugin.generateCreatorAssist(container.geminiAiEngine, mode, topicOrUrl, settings)
                .onSuccess { _aiCreatorOutput.value = it }
                .onFailure { _statusBanner.value = it.message ?: "YouTube AI assist failed." }
            _aiCreatorLoading.value = false
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            ytPlugin.clearHistory()
            _statusBanner.value = "Cleared YouTube Plugin activity log."
        }
    }

    fun shareText(text: String) {
        com.example.core.FileShareHelper.shareText(getApplication(), text, "ZORVEX YouTube Plugin")
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun handleApiError(error: Throwable, fallbackMsg: String) {
        if (error is YouTubeUnauthorizedException) {
            viewModelScope.launch { oauthManager.clearSessionToken() }
        }
        _statusBanner.value = error.message ?: fallbackMsg
    }
}
