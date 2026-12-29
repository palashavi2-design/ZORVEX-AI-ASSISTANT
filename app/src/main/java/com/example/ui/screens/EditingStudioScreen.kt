package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.preferences.ZorvexSettingsState
import com.example.editor.EditorClip
import com.example.editor.EditorCropPreset
import com.example.editor.EditorExportConfig
import com.example.editor.EditorExportResolution
import com.example.editor.EditorFilterPreset
import com.example.editor.EditorToolTab
import com.example.ui.EditingStudioViewModel
import com.example.ui.EditorExportState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.VoidBlack

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditingStudioScreen(
    settings: ZorvexSettingsState,
    initialMediaUri: Uri? = null,
    onBack: () -> Unit,
    editorViewModel: EditingStudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val project by editorViewModel.project.collectAsStateWithLifecycle()
    val canUndo by editorViewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by editorViewModel.canRedo.collectAsStateWithLifecycle()
    val selectedClipId by editorViewModel.selectedClipId.collectAsStateWithLifecycle()
    val activeTab by editorViewModel.activeToolTab.collectAsStateWithLifecycle()
    val zoom by editorViewModel.timelineZoom.collectAsStateWithLifecycle()
    val playheadMs by editorViewModel.playheadMs.collectAsStateWithLifecycle()
    val thumbnails by editorViewModel.clipThumbnails.collectAsStateWithLifecycle()
    val exportState by editorViewModel.exportState.collectAsStateWithLifecycle()
    val statusMessage by editorViewModel.statusMessage.collectAsStateWithLifecycle()
    val aiNotes by editorViewModel.aiAssistantNotes.collectAsStateWithLifecycle()
    val isRecordingVo by editorViewModel.isRecordingVoiceover.collectAsStateWithLifecycle()
    val savedProjects by editorViewModel.savedProjects.collectAsStateWithLifecycle()

    LaunchedEffect(initialMediaUri) {
        if (initialMediaUri != null && project.clips.none { it.uriString == initialMediaUri.toString() }) {
            editorViewModel.addMediaUri(initialMediaUri, "Studio Clip", isImage = false)
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showProjectsDialog by remember { mutableStateOf(false) }

    var exportRes by rememberSaveable {
        mutableStateOf(
            EditorExportResolution.entries.find { it.label == settings.editorDefaultResolution }
                ?: EditorExportResolution.P1080
        )
    }
    var exportFps by rememberSaveable { mutableIntStateOf(settings.editorDefaultFps) }
    var exportIncludeAudio by rememberSaveable { mutableStateOf(true) }

    var textInput by rememberSaveable { mutableStateOf("") }
    var captionHint by rememberSaveable { mutableStateOf("") }

    val selectedClip: EditorClip? = selectedClipId?.let { id -> project.clips.find { it.id == id } }
        ?: project.clips.firstOrNull()

    val visualMediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isImg = mime.startsWith("image/")
            editorViewModel.addMediaUri(uri, if (isImg) "Photo" else "Video", isImage = isImg)
        }
    }

    val overlayPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            editorViewModel.addOverlayUri(uri, "PIP Overlay")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            editorViewModel.addAudioUri(uri, "Audio Track")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) editorViewModel.toggleVoiceoverRecording()
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(project.clips, selectedClip) {
        if (project.clips.isNotEmpty()) {
            val mediaItems = project.clips.map { clip ->
                val b = MediaItem.Builder().setUri(Uri.parse(clip.uriString))
                if (clip.isImage) {
                    b.setMimeType(MimeTypes.IMAGE_PNG).setImageDurationMs((clip.trimEndMs - clip.trimStartMs).coerceAtLeast(1000L))
                } else {
                    b.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs)
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                }
                b.build()
            }
            exoPlayer.setMediaItems(mediaItems)
            exoPlayer.setPlaybackSpeed(selectedClip?.speed ?: 1f)
            runCatching { exoPlayer.setVideoEffects(editorViewModel.getPreviewEffectsForSelected()) }
            exoPlayer.prepare()
        } else {
            exoPlayer.clearMediaItems()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .testTag("editing_studio_screen")
    ) {
        // TOP EDITOR HEADER: Back, Project Name, Undo, Redo, Export
        Surface(
            color = DeepNavy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricCyan)
                }
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showProjectsDialog = true }
                )
                IconButton(
                    onClick = { editorViewModel.undo() },
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = { editorViewModel.redo() },
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = { editorViewModel.saveProjectNow() },
                    modifier = Modifier.testTag("editor_save_project_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Save Project Backup", tint = EmeraldPulse)
                }
                Button(
                    onClick = { showExportDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    modifier = Modifier.testTag("editor_export_button")
                ) {
                    Text("Export")
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(color = ElectricCyan.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ElectricCyan, modifier = Modifier.weight(1f))
                    TextButton(onClick = { editorViewModel.clearStatusMessage() }) { Text("OK") }
                }
            }
        }

        // CENTER: VIDEO PREVIEW CANVAS + PLAY/PAUSE + PREV/NEXT FRAME + FULLSCREEN
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFullscreen) 320.dp else 195.dp)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (project.clips.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No Video or Photo Loaded", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { visualMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.testTag("editor_add_media_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import Video / Photo")
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                // Live preview overlay of active texts / stickers
                if (project.textOverlays.isNotEmpty() || project.stickers.isNotEmpty() || project.captions.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        project.stickers.firstOrNull()?.let { st ->
                            Text(
                                text = st.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricCyan,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                        (project.textOverlays.lastOrNull()?.text ?: project.captions.firstOrNull()?.text)?.let { overlayTxt ->
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                Text(
                                    text = overlayTxt,
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Transport bar: Play/Pause, Prev Frame, Next Frame, Add Media, Fullscreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DeepNavy)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "%.1fs / %.1fs".format(playheadMs / 1000f, project.totalDurationMs / 1000f),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    val nextPos = (exoPlayer.currentPosition - 33L).coerceAtLeast(0L)
                    exoPlayer.seekTo(nextPos)
                    editorViewModel.stepFrame(-33L)
                }) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous frame")
                }
                IconButton(
                    onClick = {
                        if (isPlaying) {
                            exoPlayer.pause()
                            isPlaying = false
                        } else {
                            exoPlayer.play()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.testTag("editor_play_pause_button")
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = ElectricCyan
                    )
                }
                IconButton(onClick = {
                    val nextPos = (exoPlayer.currentPosition + 33L).coerceAtMost(project.totalDurationMs)
                    exoPlayer.seekTo(nextPos)
                    editorViewModel.stepFrame(33L)
                }) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next frame")
                }
            }
            Row {
                IconButton(onClick = {
                    visualMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add clip")
                }
                IconButton(onClick = { isFullscreen = !isFullscreen }) {
                    Icon(
                        if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Toggle fullscreen preview"
                    )
                }
            }
        }

        // MULTI-TRACK TIMELINE (Video, Audio, Text, Stickers/Overlay + Zoom + Playhead)
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070D19))
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Playhead", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Slider(
                        value = playheadMs.toFloat(),
                        onValueChange = { pos ->
                            editorViewModel.setPlayheadMs(pos.toLong())
                            exoPlayer.seekTo(pos.toLong())
                        },
                        valueRange = 0f..project.totalDurationMs.toFloat().coerceAtLeast(1000f),
                        modifier = Modifier.weight(1f).testTag("editor_playhead_slider")
                    )
                    OutlinedButton(
                        onClick = {
                            val nextZoom = if (zoom >= 2.5f) 1.0f else zoom + 0.5f
                            editorViewModel.setTimelineZoom(nextZoom)
                        }
                    ) {
                        Text("${zoom}x")
                    }
                }

                // Track 1: Video / Image Clips with real extracted thumbnails
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    items(project.clips, key = { it.id }) { clip ->
                        val isSel = clip.id == selectedClip?.id
                        val widthDp = ((clip.effectiveDurationMs / 1000f) * 34f * zoom).coerceIn(92f, 260f).dp
                        val thumbs = thumbnails[clip.id].orEmpty()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DeepNavy,
                            border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) ElectricCyan else Color(0xFF284266)),
                            modifier = Modifier
                                .width(widthDp)
                                .height(46.dp)
                                .clickable { editorViewModel.selectClip(clip.id) }
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (thumbs.isNotEmpty()) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        thumbs.forEach { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.weight(1f).fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${clip.label} (${clip.speed}x)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Track 2: Audio Track Waveform
                if (project.audioTracks.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(project.audioTracks, key = { it.id }) { tr ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PlasmaViolet.copy(alpha = 0.25f),
                                border = BorderStroke(1.dp, PlasmaViolet),
                                modifier = Modifier.width(180.dp).height(28.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                ) {
                                    Text(tr.label, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(64.dp), maxLines = 1)
                                    Canvas(modifier = Modifier.weight(1f).height(20.dp)) {
                                        val bars = tr.waveformBars.ifEmpty { listOf(0.4f, 0.7f, 0.5f, 0.8f) }
                                        val bw = size.width / (bars.size * 1.6f)
                                        bars.forEachIndexed { idx, v ->
                                            val bh = size.height * v
                                            drawRect(
                                                color = ElectricCyan,
                                                topLeft = Offset(idx * bw * 1.6f, (size.height - bh) / 2f),
                                                size = Size(bw, bh)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Track 3: Text, Captions, Stickers & Overlay indicators
                if (project.textOverlays.isNotEmpty() || project.stickers.isNotEmpty() || project.overlays.isNotEmpty() || project.captions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        project.textOverlays.forEach { t ->
                            Surface(shape = RoundedCornerShape(6.dp), color = ElectricCyan.copy(alpha = 0.20f)) {
                                Text("T: ${t.text}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        project.captions.take(3).forEach { c ->
                            Surface(shape = RoundedCornerShape(6.dp), color = EmeraldPulse.copy(alpha = 0.20f)) {
                                Text("CC: ${c.text.take(18)}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        project.stickers.forEach { s ->
                            Surface(shape = RoundedCornerShape(6.dp), color = PlasmaViolet.copy(alpha = 0.22f)) {
                                Text(s.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        project.overlays.forEach { o ->
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFF1F3A5F)) {
                                Text("PIP: ${o.label}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        // ACTIVE TOOL CONTROLS AREA
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeTab) {
                EditorToolTab.EDIT -> {
                    Text("Clip Edit (${selectedClip?.label ?: "No clip selected"})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editorViewModel.splitSelectedClipAtPlayhead() }) { Text("Split") }
                        OutlinedButton(onClick = { editorViewModel.duplicateSelectedClip() }) { Text("Duplicate") }
                        OutlinedButton(onClick = { editorViewModel.createFreezeFrameFromPlayhead() }) { Text("Freeze Frame") }
                        OutlinedButton(onClick = { editorViewModel.updateSelectedClip { it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) } }) { Text("Rotate 90°") }
                        OutlinedButton(onClick = { editorViewModel.moveSelectedClip(-1) }) { Text("Move Left") }
                        OutlinedButton(onClick = { editorViewModel.moveSelectedClip(1) }) { Text("Move Right") }
                        OutlinedButton(onClick = { editorViewModel.deleteSelectedClip() }) { Text("Delete Clip", color = CrimsonAlert) }
                    }
                    if (selectedClip != null) {
                        Text("Speed: ${"%.2f".format(selectedClip.speed)}x (${selectedClip.speedRampPreset})", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = selectedClip.speed,
                            onValueChange = { spd -> editorViewModel.updateSelectedClip { it.copy(speed = spd) } },
                            valueRange = 0.25f..3.0f
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Linear", "Montage Ramp", "Hero Slow-Mo", "Bullet").forEach { ramp ->
                                FilterChip(
                                    selected = selectedClip.speedRampPreset == ramp,
                                    onClick = {
                                        val s = when (ramp) {
                                            "Hero Slow-Mo" -> 0.5f
                                            "Bullet" -> 2.0f
                                            else -> 1.0f
                                        }
                                        editorViewModel.updateSelectedClip { it.copy(speedRampPreset = ramp, speed = s) }
                                    },
                                    label = { Text(ramp) }
                                )
                            }
                        }
                        Text("Aspect / Crop", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EditorCropPreset.entries.forEach { cp ->
                                FilterChip(
                                    selected = selectedClip.cropPreset == cp,
                                    onClick = { editorViewModel.updateSelectedClip { it.copy(cropPreset = cp) } },
                                    label = { Text(cp.label) }
                                )
                            }
                        }
                        Text("Trim End (${selectedClip.trimEndMs / 1000f}s)", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = selectedClip.trimEndMs.toFloat(),
                            onValueChange = { endMs ->
                                editorViewModel.updateSelectedClip {
                                    it.copy(trimEndMs = endMs.toLong().coerceAtLeast(it.trimStartMs + 400L))
                                }
                            },
                            valueRange = 500f..selectedClip.sourceDurationMs.toFloat().coerceAtLeast(1000f)
                        )
                    }
                }

                EditorToolTab.AUDIO -> {
                    Text("Audio Mixing & Voiceover", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Import Audio / Music")
                        }
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) editorViewModel.toggleVoiceoverRecording()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingVo) CrimsonAlert else ElectricCyan
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (isRecordingVo) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (isRecordingVo) "Stop Rec" else "Record Voiceover")
                        }
                    }
                    selectedClip?.let { clip ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Mute Original Clip Audio")
                            Switch(
                                checked = clip.muteAudio,
                                onCheckedChange = { m -> editorViewModel.updateSelectedClip { it.copy(muteAudio = m) } }
                            )
                        }
                    }
                    project.audioTracks.forEach { tr ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("${tr.label} • Volume ${(tr.volume * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = tr.volume,
                                onValueChange = { v -> editorViewModel.setAudioTrackVolume(tr.id, v) },
                                valueRange = 0f..1.5f
                            )
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("AI Noise Reduction")
                                Switch(checked = tr.noiseReduced, onCheckedChange = { editorViewModel.toggleAudioNoiseReduction(tr.id) })
                            }
                        }
                    }
                }

                EditorToolTab.TEXT -> {
                    Text("3D Text & Kinetic Titles", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            label = { Text("Enter title text") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                editorViewModel.addTextOverlay(textInput)
                                textInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                        ) {
                            Text("Add")
                        }
                    }
                    project.textOverlays.forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${t.text} (${t.startMs / 1000f}s–${t.endMs / 1000f}s)")
                            IconButton(onClick = { editorViewModel.removeTextOverlay(t.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete text", tint = CrimsonAlert)
                            }
                        }
                    }
                }

                EditorToolTab.STICKERS -> {
                    Text("Motion Graphics & HUD Stickers", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("[ZORVEX CORE]", "[REC • LIVE]", "[SUBSCRIBE]", "[AI VERIFIED]", "[4K ULTRA]", "[PRO CUT]").forEach { badge ->
                            FilledTonalButton(onClick = { editorViewModel.addSticker(badge) }) {
                                Text(badge)
                            }
                        }
                    }
                }

                EditorToolTab.EFFECTS -> {
                    Text("Transitions, Keyframes & Compositing FX", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    selectedClip?.let { clip ->
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("None", "Crossfade", "Glitch RGB", "Zoom Warp", "Light Leak").forEach { tr ->
                                FilterChip(
                                    selected = clip.transitionType == tr,
                                    onClick = { editorViewModel.updateSelectedClip { it.copy(transitionType = tr) } },
                                    label = { Text(tr) }
                                )
                            }
                        }
                        Text("Keyframe Zoom End: ${"%.2f".format(clip.keyframeZoomEnd)}x")
                        Slider(
                            value = clip.keyframeZoomEnd,
                            onValueChange = { z -> editorViewModel.updateSelectedClip { it.copy(keyframeZoomEnd = z) } },
                            valueRange = 0.7f..1.6f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Green Screen / Chroma Key Metadata")
                            Switch(
                                checked = clip.chromaKeyEnabled,
                                onCheckedChange = { c -> editorViewModel.updateSelectedClip { it.copy(chromaKeyEnabled = c) } }
                            )
                        }
                    }
                }

                EditorToolTab.OVERLAY -> {
                    Text("Picture-in-Picture & Masking Overlays", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Button(
                        onClick = { overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                    ) {
                        Text("Add PIP Photo / Video Overlay")
                    }
                    selectedClip?.let { clip ->
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("None", "Circle Mask", "Split Screen", "Rectangle").forEach { mask ->
                                FilterChip(
                                    selected = clip.maskShape == mask,
                                    onClick = { editorViewModel.updateSelectedClip { it.copy(maskShape = mask) } },
                                    label = { Text(mask) }
                                )
                            }
                        }
                    }
                }

                EditorToolTab.CAPTIONS -> {
                    Text("AI Auto-Captions & Multilingual Subtitles", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    OutlinedTextField(
                        value = captionHint,
                        onValueChange = { captionHint = it },
                        label = { Text("Video speech / topic context (${settings.language.displayName})") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { editorViewModel.generateAiCaptions(captionHint, settings) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Generate Timed AI Captions")
                    }
                    project.captions.forEach { seg ->
                        Text("${seg.startMs}ms–${seg.endMs}ms: ${seg.text}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                EditorToolTab.FILTERS -> {
                    Text("Media3 Color Filters & LUTs", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorFilterPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedClip?.filterPreset == preset,
                                onClick = { editorViewModel.updateSelectedClip { it.copy(filterPreset = preset) } },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }

                EditorToolTab.ADJUST -> {
                    Text("Color Grading, Contrast & HSL", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    selectedClip?.let { clip ->
                        Text("Contrast: ${"%.2f".format(clip.contrast)}")
                        Slider(value = clip.contrast, onValueChange = { v -> editorViewModel.updateSelectedClip { it.copy(contrast = v) } }, valueRange = -0.5f..0.5f)
                        Text("Saturation: ${clip.saturation.toInt()}")
                        Slider(value = clip.saturation, onValueChange = { v -> editorViewModel.updateSelectedClip { it.copy(saturation = v) } }, valueRange = -100f..100f)
                        Text("Hue Shift: ${clip.hue.toInt()}°")
                        Slider(value = clip.hue, onValueChange = { v -> editorViewModel.updateSelectedClip { it.copy(hue = v) } }, valueRange = -180f..180f)
                    }
                }

                EditorToolTab.AI_TOOLS -> {
                    Text("ZORVEX AI Editing Co-Pilot", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { editorViewModel.runAiAutoEdit(settings) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("AI Auto Edit & Scene Plan")
                        }
                        FilledTonalButton(
                            onClick = { editorViewModel.generateAiCaptions(project.name, settings) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("AI Subtitles")
                        }
                    }
                    if (!aiNotes.isNullOrBlank()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(aiNotes.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // BOTTOM TOOLBAR: 10 CapCut-inspired Tool Tabs
        Surface(color = DeepNavy, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorToolTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { editorViewModel.setToolTab(tab) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    }

    // EXPORT CONFIGURATION & REAL PROGRESS DIALOG
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (exportState !is EditorExportState.Exporting) showExportDialog = false },
            title = { Text("Export MP4 Video", color = ElectricCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Resolution", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorExportResolution.entries.forEach { res ->
                            FilterChip(
                                selected = exportRes == res,
                                onClick = { exportRes = res },
                                label = { Text(res.label) }
                            )
                        }
                    }
                    Text("Frame Rate", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24, 30, 60, 120).forEach { fps ->
                            FilterChip(
                                selected = exportFps == fps,
                                onClick = { exportFps = fps },
                                label = { Text("$fps fps") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include Audio Tracks")
                        Switch(checked = exportIncludeAudio, onCheckedChange = { exportIncludeAudio = it })
                    }
                    when (val st = exportState) {
                        is EditorExportState.Exporting -> {
                            Text("Transcoding via Media3 Transformer: ${(st.progress * 100).toInt()}%", color = ElectricCyan)
                            LinearProgressIndicator(progress = { st.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        }
                        is EditorExportState.Completed -> {
                            Text("Export complete: ${st.file.name}", color = EmeraldPulse)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { editorViewModel.saveExportedToGallery(st.file) }, modifier = Modifier.weight(1f)) { Text("Save Gallery") }
                                FilledTonalButton(onClick = { editorViewModel.shareExportedFile(st.file) }, modifier = Modifier.weight(1f)) { Text("Share MP4") }
                            }
                        }
                        is EditorExportState.Error -> Text(st.message, color = CrimsonAlert)
                        EditorExportState.Idle -> {}
                    }
                }
            },
            confirmButton = {
                if (exportState is EditorExportState.Exporting) {
                    TextButton(onClick = { editorViewModel.cancelExport() }) { Text("Cancel Export") }
                } else {
                    Button(
                        onClick = {
                            editorViewModel.startExport(
                                EditorExportConfig(resolution = exportRes, fps = exportFps, includeAudio = exportIncludeAudio)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan)
                    ) {
                        Text("Start Export")
                    }
                }
            },
            dismissButton = {
                if (exportState !is EditorExportState.Exporting) {
                    TextButton(onClick = {
                        editorViewModel.resetExportState()
                        showExportDialog = false
                    }) { Text("Close") }
                }
            }
        )
    }

    // SAVED PROJECT BACKUPS DIALOG
    if (showProjectsDialog) {
        var nameInput by remember(project.name) { mutableStateOf(project.name) }
        AlertDialog(
            onDismissRequest = { showProjectsDialog = false },
            title = { Text("Project Backup & Restore") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Project Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            editorViewModel.renameProject(nameInput)
                            editorViewModel.saveProjectNow()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Project Snapshot")
                    }
                    savedProjects.take(5).forEach { saved ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(saved.name, modifier = Modifier.weight(1f).clickable {
                                editorViewModel.loadProjectBackup(saved)
                                showProjectsDialog = false
                            })
                            IconButton(onClick = { editorViewModel.deleteProjectBackup(saved) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete backup", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editorViewModel.renameProject(nameInput)
                    showProjectsDialog = false
                }) { Text("Done") }
            }
        )
    }
}
