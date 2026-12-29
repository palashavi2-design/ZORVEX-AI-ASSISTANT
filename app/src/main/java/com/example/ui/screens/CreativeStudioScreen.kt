package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.creative.CreativeAspectRatio
import com.example.creative.CreativeQuality
import com.example.creative.CreativeStyle
import com.example.creative.ImageStudioMode
import com.example.creative.VideoStudioMode
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.CreativeStudioViewModel
import com.example.ui.CreativeUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import java.io.File
import kotlin.math.roundToInt

private const val MAX_VIDEO_PROMPT_CHARS = 10_000

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreativeStudioScreen(
    settings: ZorvexSettingsState,
    onOpenInEditor: (Uri) -> Unit,
    creativeViewModel: CreativeStudioViewModel = viewModel()
) {
    val imageState by creativeViewModel.imageState.collectAsStateWithLifecycle()
    val videoState by creativeViewModel.videoState.collectAsStateWithLifecycle()
    val sourceBitmap by creativeViewModel.sourceBitmap.collectAsStateWithLifecycle()
    val storyboard by creativeViewModel.storyboardScenes.collectAsStateWithLifecycle()
    val history by creativeViewModel.history.collectAsStateWithLifecycle()
    val banner by creativeViewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Image, 1=Video, 2=History

    var imagePrompt by rememberSaveable { mutableStateOf("") }
    var imageMode by rememberSaveable { mutableStateOf(ImageStudioMode.TEXT_TO_IMAGE) }
    var imageStyle by rememberSaveable { mutableStateOf(CreativeStyle.CINEMATIC) }
    var imageRatio by rememberSaveable { mutableStateOf(CreativeAspectRatio.SQUARE_1_1) }
    var imageQuality by rememberSaveable { mutableStateOf(CreativeQuality.STANDARD_1K) }

    var videoPrompt by rememberSaveable { mutableStateOf("") }
    var videoMode by rememberSaveable { mutableStateOf(VideoStudioMode.AI_STORY) }
    var videoStyle by rememberSaveable { mutableStateOf(CreativeStyle.CINEMATIC) }
    var videoRatio by rememberSaveable { mutableStateOf(CreativeAspectRatio.PORTRAIT_9_16) }
    var videoDurationSec by rememberSaveable { mutableIntStateOf(15) }
    var includeVoiceover by rememberSaveable { mutableStateOf(true) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) creativeViewModel.setSourceUri(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("creative_studio_screen")
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Image Studio") },
                icon = { Icon(Icons.Default.Image, contentDescription = null) },
                modifier = Modifier.testTag("creative_tab_image")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Video Studio") },
                icon = { Icon(Icons.Default.MovieCreation, contentDescription = null) },
                modifier = Modifier.testTag("creative_tab_video")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("History (${history.size})") },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                modifier = Modifier.testTag("creative_tab_history")
            )
        }

        if (!banner.isNullOrBlank()) {
            Surface(
                color = ElectricCyan.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(banner.orEmpty(), color = ElectricCyan, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { creativeViewModel.clearBanner() }) { Text("OK") }
                }
            }
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("AI Image Studio", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ImageStudioMode.entries.forEach { m ->
                                FilterChip(
                                    selected = imageMode == m,
                                    onClick = { imageMode = m },
                                    label = { Text(m.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (sourceBitmap != null) "Change Reference Photo" else "Pick Reference Photo")
                            }
                            if (sourceBitmap != null) {
                                OutlinedButton(onClick = { creativeViewModel.clearSourceBitmap() }) {
                                    Text("Clear")
                                }
                            }
                        }
                        sourceBitmap?.let { bmp ->
                            Spacer(Modifier.height(8.dp))
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Source image",
                                modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = imagePrompt,
                            onValueChange = { imagePrompt = it.take(4000) },
                            label = { Text("Describe visual concept or edit instructions") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("image_prompt_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Visual Style", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreativeStyle.entries.forEach { st ->
                                FilterChip(selected = imageStyle == st, onClick = { imageStyle = st }, label = { Text(st.label) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Aspect Ratio & Output Tier", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreativeAspectRatio.entries.forEach { ar ->
                                FilterChip(selected = imageRatio == ar, onClick = { imageRatio = ar }, label = { Text(ar.label) })
                            }
                            CreativeQuality.entries.forEach { q ->
                                FilterChip(selected = imageQuality == q, onClick = { imageQuality = q }, label = { Text(q.label) })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { creativeViewModel.generateImage(imagePrompt, imageMode, imageStyle, imageRatio, imageQuality) },
                            enabled = imagePrompt.isNotBlank() && imageState !is CreativeUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.fillMaxWidth().testTag("generate_image_button")
                        ) {
                            Text("Generate AI Image")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Powered by Firebase AI Logic (${imageQuality.modelName}). Requires Firebase Blaze plan on your project.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    when (val st = imageState) {
                        is CreativeUiState.Loading -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(28.dp))
                                Text(st.status, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is CreativeUiState.ImageReady -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = st.bitmap.asImageBitmap(),
                                contentDescription = "Generated AI image",
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { creativeViewModel.saveImageToGallery(st.file) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save")
                                }
                                FilledTonalButton(
                                    onClick = { creativeViewModel.shareFile(st.file, "image/png") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                        is CreativeUiState.Error -> GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = CrimsonAlert) {
                            Text(st.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                        }
                        else -> {}
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("AI Video & Storyboard Studio", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VideoStudioMode.entries.forEach { vm ->
                                FilterChip(selected = videoMode == vm, onClick = { videoMode = vm }, label = { Text(vm.label) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Video Duration: ${videoDurationSec}s",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan,
                                modifier = Modifier.testTag("video_duration_label")
                            )
                            Text("Range: 5s – 120s (step 5s)", style = MaterialTheme.typography.labelSmall)
                        }
                        Slider(
                            value = videoDurationSec.toFloat(),
                            onValueChange = { raw ->
                                val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(5, 120)
                                videoDurationSec = stepped
                            },
                            valueRange = 5f..120f,
                            steps = 22,
                            modifier = Modifier.fillMaxWidth().testTag("video_duration_slider")
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = videoPrompt,
                            onValueChange = { if (it.length <= MAX_VIDEO_PROMPT_CHARS) videoPrompt = it },
                            label = { Text("Video Story / Ad / Shorts Script Prompt") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("video_prompt_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "${videoPrompt.length} / $MAX_VIDEO_PROMPT_CHARS",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (videoPrompt.length >= 9800) CrimsonAlert else ElectricCyan,
                                modifier = Modifier.testTag("video_char_counter")
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Synthesize AI Voiceover Narration", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = includeVoiceover, onCheckedChange = { includeVoiceover = it })
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreativeStyle.entries.forEach { st ->
                                FilterChip(selected = videoStyle == st, onClick = { videoStyle = st }, label = { Text(st.label) })
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CreativeAspectRatio.entries.forEach { ar ->
                                FilterChip(selected = videoRatio == ar, onClick = { videoRatio = ar }, label = { Text(ar.label) })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                creativeViewModel.generateStoryboardAndVideo(
                                    prompt = videoPrompt,
                                    mode = videoMode,
                                    style = videoStyle,
                                    aspectRatio = videoRatio,
                                    durationSec = videoDurationSec,
                                    includeVoiceover = includeVoiceover,
                                    settings = settings
                                )
                            },
                            enabled = videoPrompt.isNotBlank() && videoState !is CreativeUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.fillMaxWidth().testTag("generate_video_button")
                        ) {
                            Text("Generate Storyboard & Assemble MP4")
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Pipeline: Gemini plans scenes -> Gemini Nano Banana renders each keyframe -> Android TTS narrates -> Media3 Transformer compiles a real MP4.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    when (val vst = videoState) {
                        is CreativeUiState.Loading -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(vst.status, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { vst.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        }
                        is CreativeUiState.VideoReady -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Rendered MP4 Ready (${vst.durationSec}s)", style = MaterialTheme.typography.titleMedium, color = EmeraldPulse)
                            Spacer(Modifier.height(8.dp))
                            SimpleMp4PreviewPlayer(file = vst.file)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = { creativeViewModel.saveVideoToGallery(vst.file) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save")
                                }
                                FilledTonalButton(
                                    onClick = { creativeViewModel.shareFile(vst.file, "video/mp4") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share")
                                }
                                Button(
                                    onClick = { onOpenInEditor(Uri.fromFile(vst.file)) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }
                        is CreativeUiState.Error -> GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = CrimsonAlert) {
                            Text(vst.message, color = CrimsonAlert)
                        }
                        else -> {}
                    }
                }

                if (storyboard.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Scene Storyboard (${storyboard.size} scenes)", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(
                                onClick = {
                                    creativeViewModel.reassembleStoryboardMp4(
                                        prompt = videoPrompt,
                                        mode = videoMode,
                                        style = videoStyle,
                                        aspectRatio = videoRatio,
                                        includeVoiceover = includeVoiceover,
                                        settings = settings
                                    )
                                }
                            ) {
                                Text("Rebuild MP4")
                            }
                        }
                    }
                    items(storyboard, key = { it.sceneNumber }) { sc ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Scene ${sc.sceneNumber}: ${sc.title} (${sc.durationSec}s)", fontWeight = FontWeight.Bold, color = ElectricCyan)
                                    Text(sc.narrationLine, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(
                                    onClick = { creativeViewModel.regenerateSingleScene(sc.sceneNumber - 1, videoStyle, videoRatio) }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Regenerate scene ${sc.sceneNumber}", tint = ElectricCyan)
                                }
                            }
                            if (sc.imagePath.isNotBlank() && File(sc.imagePath).exists()) {
                                val bmp = remember(sc.imagePath) { BitmapFactory.decodeFile(sc.imagePath) }
                                if (bmp != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = sc.title,
                                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            } else if (sc.errorMessage.isNotBlank()) {
                                Text(sc.errorMessage, color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (history.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No generated images or videos yet.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                items(history, key = { it.id }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.assetType} • ${item.mode} (${item.style})", color = ElectricCyan, fontWeight = FontWeight.SemiBold)
                                Text(item.prompt, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                            IconButton(onClick = { creativeViewModel.deleteHistoryItem(item) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete asset", tint = CrimsonAlert)
                            }
                        }
                        if (item.filePath.isNotBlank() && File(item.filePath).exists()) {
                            val file = File(item.filePath)
                            Spacer(Modifier.height(6.dp))
                            if (item.assetType == "IMAGE") {
                                val bmp = remember(item.filePath) { BitmapFactory.decodeFile(item.filePath) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = item.prompt,
                                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { creativeViewModel.saveImageToGallery(file) }, modifier = Modifier.weight(1f)) { Text("Save") }
                                    OutlinedButton(onClick = { creativeViewModel.shareFile(file, "image/png") }, modifier = Modifier.weight(1f)) { Text("Share") }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { creativeViewModel.saveVideoToGallery(file) }, modifier = Modifier.weight(1f)) { Text("Save MP4") }
                                    OutlinedButton(onClick = { creativeViewModel.shareFile(file, "video/mp4") }, modifier = Modifier.weight(1f)) { Text("Share") }
                                    Button(onClick = { onOpenInEditor(Uri.fromFile(file)) }, modifier = Modifier.weight(1f)) { Text("Edit") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpleMp4PreviewPlayer(file: File) {
    val context = LocalContext.current
    val player = remember(file.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
