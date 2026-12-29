package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ZorvexSettingsState
import com.example.plugins.YOUTUBE_VIDEO_CATEGORIES
import com.example.plugins.YouTubeAuthState
import com.example.plugins.YouTubeCaptionTrack
import com.example.plugins.YouTubeChannelInfo
import com.example.plugins.YouTubeVideoDetails
import com.example.plugins.YouTubeVideoUpdateSpec
import com.example.plugins.YouTubeVideoUploadSpec
import com.example.ui.AppPluginsViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeUploadStudioSection(
    settings: ZorvexSettingsState,
    authState: YouTubeAuthState,
    studioLoading: Boolean,
    aiLoading: Boolean,
    uploadProgress: Float?,
    pluginsViewModel: AppPluginsViewModel
) {
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedThumbUri by remember { mutableStateOf<Uri?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var tagsCsv by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("22") }
    var privacyStatus by rememberSaveable { mutableStateOf("private") }
    var license by rememberSaveable { mutableStateOf("youtube") }
    var madeForKids by rememberSaveable { mutableStateOf(false) }
    var embeddable by rememberSaveable { mutableStateOf(true) }
    var publicStats by rememberSaveable { mutableStateOf(true) }
    var defaultLang by rememberSaveable { mutableStateOf("en") }
    var publishAt by rememberSaveable { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) selectedVideoUri = uri }

    val thumbPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) selectedThumbUri = uri }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("yt_upload_panel")) {
        Text("Upload Video to YouTube", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        Spacer(Modifier.height(6.dp))
        Text(
            "Select any video and optional thumbnail using Android Photo Picker, configure full studio settings, or auto-fill SEO with AI.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                modifier = Modifier.weight(1f).testTag("yt_pick_video_button")
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectedVideoUri != null) "Video Ready" else "Pick Video")
            }
            OutlinedButton(
                onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectedThumbUri != null) "Thumb Ready" else "Thumbnail")
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(100) },
            label = { Text("Video Title (${title.length}/100)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("yt_upload_title_input")
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(5000) },
            label = { Text("Description (${description.length}/5000)") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = tagsCsv,
            onValueChange = { tagsCsv = it },
            label = { Text("Tags (comma separated)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                pluginsViewModel.generateAiSeoForDraft(title.ifBlank { description }, settings) { aiTitle, aiDesc, aiTags ->
                    title = aiTitle
                    description = aiDesc
                    tagsCsv = aiTags
                }
            },
            enabled = !aiLoading && (title.isNotBlank() || description.isNotBlank()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (aiLoading) "Generating SEO..." else "AI Auto-Generate Title, Description & Tags")
        }

        Spacer(Modifier.height(10.dp))
        Text("Visibility", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("public", "unlisted", "private").forEach { mode ->
                FilterChip(
                    selected = privacyStatus == mode,
                    onClick = { privacyStatus = mode },
                    label = { Text(mode.replaceFirstChar { it.uppercase() }) }
                )
            }
        }
        if (privacyStatus == "private") {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = publishAt,
                onValueChange = { publishAt = it },
                label = { Text("Optional Schedule (ISO-8601 e.g. 2026-12-30T14:00:00Z)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(8.dp))
        Text("Category", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            YOUTUBE_VIDEO_CATEGORIES.forEach { cat ->
                FilterChip(
                    selected = categoryId == cat.id,
                    onClick = { categoryId = cat.id },
                    label = { Text(cat.label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("License & Language", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = license == "youtube", onClick = { license = "youtube" }, label = { Text("Standard YouTube") })
            FilterChip(selected = license == "creativeCommon", onClick = { license = "creativeCommon" }, label = { Text("Creative Commons") })
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = defaultLang,
            onValueChange = { defaultLang = it },
            label = { Text("Default Language Code (en, hi, bn)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))
        StudioSettingSwitch("Made for Kids", madeForKids) { madeForKids = it }
        StudioSettingSwitch("Allow Embedding", embeddable) { embeddable = it }
        StudioSettingSwitch("Show View & Like Counts Publicly", publicStats) { publicStats = it }

        if (uploadProgress != null) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { uploadProgress },
                modifier = Modifier.fillMaxWidth(),
                color = ElectricCyan
            )
            Text("Uploading ${(uploadProgress * 100).toInt()}%...", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                val uri = selectedVideoUri ?: return@Button
                val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                pluginsViewModel.uploadVideo(
                    videoUri = uri,
                    spec = YouTubeVideoUploadSpec(
                        title = title,
                        description = description,
                        tags = tags,
                        categoryId = categoryId,
                        privacyStatus = privacyStatus,
                        madeForKids = madeForKids,
                        embeddable = embeddable,
                        publicStatsViewable = publicStats,
                        license = license,
                        defaultLanguage = defaultLang,
                        defaultAudioLanguage = defaultLang,
                        publishAt = publishAt
                    ),
                    thumbnailUri = selectedThumbUri
                )
            },
            enabled = settings.youtubePluginEnabled && authState.isAuthorized && selectedVideoUri != null && title.isNotBlank() && !studioLoading,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            modifier = Modifier.fillMaxWidth().testTag("yt_upload_submit_button")
        ) {
            Icon(Icons.Default.CloudUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (authState.isAuthorized) "Upload Video to YouTube" else "Connect YouTube Full Access First")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouTubeMetadataSettingsEditorSection(
    settings: ZorvexSettingsState,
    authState: YouTubeAuthState,
    channelInfo: YouTubeChannelInfo?,
    myVideos: List<YouTubeVideoDetails>,
    selectedVideo: YouTubeVideoDetails?,
    studioLoading: Boolean,
    aiLoading: Boolean,
    pluginsViewModel: AppPluginsViewModel
) {
    var lookupInput by rememberSaveable { mutableStateOf("") }
    var confirmDeleteVideo by remember { mutableStateOf<YouTubeVideoDetails?>(null) }

    var editTitle by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.title.orEmpty()) }
    var editDesc by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.description.orEmpty()) }
    var editTags by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.tags?.joinToString(", ").orEmpty()) }
    var editCategory by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.categoryId ?: "22") }
    var editPrivacy by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.privacyStatus ?: "private") }
    var editLicense by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.license ?: "youtube") }
    var editKids by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.madeForKids ?: false) }
    var editEmbeddable by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.embeddable ?: true) }
    var editStats by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.publicStatsViewable ?: true) }
    var editLang by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.defaultLanguage.orEmpty()) }
    var editAudioLang by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.defaultAudioLanguage.orEmpty()) }
    var editPublishAt by rememberSaveable(selectedVideo?.videoId) { mutableStateOf(selectedVideo?.publishAt.orEmpty()) }

    val thumbUpdater = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val vid = selectedVideo?.videoId
        if (uri != null && vid != null) {
            pluginsViewModel.updateThumbnail(vid, uri)
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("yt_studio_editor_panel")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Channel Videos & Settings", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            IconButton(
                onClick = { pluginsViewModel.loadMyChannelAndVideos() },
                enabled = authState.isAuthorized && !studioLoading
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh channel videos", tint = ElectricCyan)
            }
        }
        if (channelInfo != null) {
            Text(
                "${channelInfo.title} • ${channelInfo.subscriberCount} subscribers • ${channelInfo.videoCount} videos",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldPulse
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = lookupInput,
                onValueChange = { lookupInput = it },
                label = { Text("Load any Video ID or URL") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { pluginsViewModel.loadVideoByUrlOrId(lookupInput) },
                enabled = authState.isAuthorized && lookupInput.isNotBlank() && !studioLoading
            ) { Text("Load") }
        }

        if (myVideos.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Tap a video to edit:", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                myVideos.take(8).forEach { v ->
                    val isSelected = selectedVideo?.videoId == v.videoId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) ElectricCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().clickable { pluginsViewModel.selectVideoForEditing(v) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(v.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${v.privacyStatus.uppercase()} • ${v.viewCount} views • ${v.tags.size} tags • ID: ${v.videoId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (selectedVideo != null) {
        Spacer(Modifier.height(12.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Editing: ${selectedVideo.videoId}", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = editTitle,
                onValueChange = { editTitle = it.take(100) },
                label = { Text("Title (${editTitle.length}/100)") },
                modifier = Modifier.fillMaxWidth().testTag("yt_edit_title_input")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = editDesc,
                onValueChange = { editDesc = it.take(5000) },
                label = { Text("Description (${editDesc.length}/5000)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = editTags,
                onValueChange = { editTags = it },
                label = { Text("Tags (comma separated)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    pluginsViewModel.generateAiSeoForDraft(editTitle.ifBlank { editDesc }, settings) { t, d, tg ->
                        editTitle = t
                        editDesc = d
                        editTags = tg
                    }
                },
                enabled = !aiLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI Optimize Title, Description & Tags")
            }

            Spacer(Modifier.height(10.dp))
            Text("Visibility & Schedule", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("public", "unlisted", "private").forEach { mode ->
                    FilterChip(
                        selected = editPrivacy == mode,
                        onClick = { editPrivacy = mode },
                        label = { Text(mode.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
            if (editPrivacy == "private") {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = editPublishAt,
                    onValueChange = { editPublishAt = it },
                    label = { Text("Scheduled PublishAt (ISO-8601)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("Category", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                YOUTUBE_VIDEO_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = editCategory == cat.id,
                        onClick = { editCategory = cat.id },
                        label = { Text(cat.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("License", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = editLicense == "youtube", onClick = { editLicense = "youtube" }, label = { Text("Standard YouTube") })
                FilterChip(selected = editLicense == "creativeCommon", onClick = { editLicense = "creativeCommon" }, label = { Text("Creative Commons") })
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editLang,
                    onValueChange = { editLang = it },
                    label = { Text("Title Lang") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = editAudioLang,
                    onValueChange = { editAudioLang = it },
                    label = { Text("Audio Lang") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
            StudioSettingSwitch("Made for Kids", editKids) { editKids = it }
            StudioSettingSwitch("Allow Embedding", editEmbeddable) { editEmbeddable = it }
            StudioSettingSwitch("Show Public Stats", editStats) { editStats = it }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val tags = editTags.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    pluginsViewModel.updateVideo(
                        YouTubeVideoUpdateSpec(
                            videoId = selectedVideo.videoId,
                            title = editTitle,
                            description = editDesc,
                            tags = tags,
                            categoryId = editCategory,
                            privacyStatus = editPrivacy,
                            madeForKids = editKids,
                            embeddable = editEmbeddable,
                            publicStatsViewable = editStats,
                            license = editLicense,
                            defaultLanguage = editLang,
                            defaultAudioLanguage = editAudioLang,
                            publishAt = editPublishAt
                        )
                    )
                },
                enabled = settings.youtubePluginEnabled && authState.isAuthorized && editTitle.isNotBlank() && !studioLoading,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                modifier = Modifier.fillMaxWidth().testTag("yt_save_video_button")
            ) {
                Text("Save All Video Changes & Settings")
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { thumbUpdater.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = authState.isAuthorized && !studioLoading,
                    modifier = Modifier.weight(1f)
                ) { Text("Change Thumbnail") }

                OutlinedButton(
                    onClick = { confirmDeleteVideo = selectedVideo },
                    enabled = authState.isAuthorized && !studioLoading,
                    modifier = Modifier.weight(1f)
                ) { Text("Delete Video", color = CrimsonAlert) }
            }
        }
    }

    confirmDeleteVideo?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteVideo = null },
            title = { Text("Delete YouTube Video?") },
            text = { Text("Permanently delete '${target.title}' (${target.videoId}) from your YouTube channel? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        pluginsViewModel.deleteVideo(target.videoId)
                        confirmDeleteVideo = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteVideo = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun YouTubeCaptionsStudioSection(
    settings: ZorvexSettingsState,
    authState: YouTubeAuthState,
    selectedVideo: YouTubeVideoDetails?,
    captions: List<YouTubeCaptionTrack>,
    downloadedText: String,
    studioLoading: Boolean,
    aiLoading: Boolean,
    pluginsViewModel: AppPluginsViewModel
) {
    var captionVideoId by rememberSaveable(selectedVideo?.videoId) {
        mutableStateOf(selectedVideo?.videoId.orEmpty())
    }
    var editingCaptionId by rememberSaveable { mutableStateOf<String?>(null) }
    var capLang by rememberSaveable { mutableStateOf("en") }
    var capName by rememberSaveable { mutableStateOf("English") }
    var capIsDraft by rememberSaveable { mutableStateOf(false) }
    var capContent by rememberSaveable { mutableStateOf("") }
    var confirmDeleteTrack by remember { mutableStateOf<YouTubeCaptionTrack?>(null) }

    LaunchedEffect(downloadedText) {
        if (downloadedText.isNotBlank()) {
            capContent = downloadedText
        }
    }

    val captionFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pluginsViewModel.readCaptionTextFromUri(uri)?.let { capContent = it }
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("yt_captions_panel")) {
        Text("Captions & Subtitles Studio", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = captionVideoId,
                onValueChange = { captionVideoId = it },
                label = { Text("Target Video ID or URL") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { pluginsViewModel.loadCaptions(captionVideoId) },
                enabled = authState.isAuthorized && captionVideoId.isNotBlank() && !studioLoading
            ) { Text("Load") }
        }

        if (captions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Existing Caption Tracks (${captions.size})", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                captions.forEach { track ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ClosedCaption, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${track.name} (${track.language})", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${track.trackKind} • ${track.status} • ${if (track.isDraft) "Draft" else "Published"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                editingCaptionId = track.captionId
                                capLang = track.language
                                capName = track.name
                                capIsDraft = track.isDraft
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit caption track", tint = ElectricCyan)
                            }
                            IconButton(onClick = { pluginsViewModel.downloadCaption(track.captionId) }) {
                                Icon(Icons.Default.Download, contentDescription = "Download caption SRT", tint = EmeraldPulse)
                            }
                            IconButton(onClick = { confirmDeleteTrack = track }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete caption track", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            if (editingCaptionId != null) "Modifying Caption Track: $editingCaptionId" else "Add New Caption Track (.SRT / .VTT)",
            style = MaterialTheme.typography.labelLarge,
            color = ElectricCyan
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = capLang,
                onValueChange = { capLang = it },
                label = { Text("Language (en, hi, bn)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = capName,
                onValueChange = { capName = it },
                label = { Text("Track Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        StudioSettingSwitch("Save as Draft (hidden from viewers)", capIsDraft) { capIsDraft = it }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = capContent,
            onValueChange = { capContent = it },
            label = { Text("SRT / VTT Subtitles or Topic for AI") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("yt_caption_content_input")
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { captionFilePicker.launch(arrayOf("text/*", "application/x-subrip")) },
                modifier = Modifier.weight(1f)
            ) { Text("Import .SRT") }
            OutlinedButton(
                onClick = {
                    pluginsViewModel.generateAiSrtCaptions(
                        topicOrScript = capContent.ifBlank { selectedVideo?.title.orEmpty() },
                        languageCode = capLang,
                        settings = settings
                    ) { capContent = it }
                },
                enabled = !aiLoading,
                modifier = Modifier.weight(1f)
            ) { Text(if (aiLoading) "Generating..." else "AI Write .SRT") }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val editId = editingCaptionId
                    if (editId != null) {
                        pluginsViewModel.updateCaption(
                            captionId = editId,
                            videoId = captionVideoId,
                            language = capLang,
                            name = capName,
                            isDraft = capIsDraft,
                            newContent = capContent.takeIf { it.isNotBlank() }
                        )
                        editingCaptionId = null
                    } else {
                        pluginsViewModel.uploadCaption(
                            videoId = captionVideoId,
                            language = capLang,
                            name = capName,
                            isDraft = capIsDraft,
                            content = capContent
                        )
                    }
                },
                enabled = settings.youtubePluginEnabled && authState.isAuthorized && captionVideoId.isNotBlank() &&
                    (editingCaptionId != null || capContent.isNotBlank()) && !studioLoading,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                modifier = Modifier.weight(1f).testTag("yt_caption_submit_button")
            ) {
                Text(if (editingCaptionId != null) "Update Caption" else "Upload Caption")
            }
            if (editingCaptionId != null) {
                OutlinedButton(onClick = { editingCaptionId = null }) { Text("Cancel Edit") }
            }
        }
    }

    confirmDeleteTrack?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteTrack = null },
            title = { Text("Delete Caption Track?") },
            text = { Text("Delete '${target.name}' (${target.language}) from this video?") },
            confirmButton = {
                Button(
                    onClick = {
                        pluginsViewModel.deleteCaption(target.captionId)
                        confirmDeleteTrack = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteTrack = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StudioSettingSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
