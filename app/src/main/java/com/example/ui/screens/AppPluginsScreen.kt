package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.findActivity
import com.example.data.preferences.ZorvexSettingsState
import com.example.plugins.PluginActionCategory
import com.example.plugins.YouTubeAppPlugin
import com.example.ui.AppPluginsViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.TelemetryChip
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppPluginsScreen(
    settings: ZorvexSettingsState,
    onToggleYoutubePlugin: (Boolean) -> Unit,
    onToggleYoutubeConfirmLaunch: (Boolean) -> Unit,
    pluginsViewModel: AppPluginsViewModel = viewModel()
) {
    val context = LocalContext.current
    val targetStatus by pluginsViewModel.targetStatus.collectAsStateWithLifecycle()
    val authState by pluginsViewModel.authState.collectAsStateWithLifecycle()
    val channelInfo by pluginsViewModel.channelInfo.collectAsStateWithLifecycle()
    val myVideos by pluginsViewModel.myVideos.collectAsStateWithLifecycle()
    val selectedVideo by pluginsViewModel.selectedVideo.collectAsStateWithLifecycle()
    val captions by pluginsViewModel.captions.collectAsStateWithLifecycle()
    val downloadedCaption by pluginsViewModel.downloadedCaptionText.collectAsStateWithLifecycle()
    val banner by pluginsViewModel.statusBanner.collectAsStateWithLifecycle()
    val history by pluginsViewModel.history.collectAsStateWithLifecycle()
    val studioLoading by pluginsViewModel.studioLoading.collectAsStateWithLifecycle()
    val uploadProgress by pluginsViewModel.uploadProgress.collectAsStateWithLifecycle()
    val aiLoading by pluginsViewModel.aiCreatorLoading.collectAsStateWithLifecycle()
    val aiOutput by pluginsViewModel.aiCreatorOutput.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    val ytMeta = pluginsViewModel.registeredPlugins.first().metadata

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        pluginsViewModel.handleConsentResult(result.data)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var videoUrlOrId by rememberSaveable { mutableStateOf("") }
    var channelHandle by rememberSaveable { mutableStateOf("") }
    var creatorTopic by rememberSaveable { mutableStateOf("") }
    var creatorMode by rememberSaveable { mutableStateOf("SEO Title, Description & Tags") }

    LaunchedEffect(Unit) {
        pluginsViewModel.refreshPluginStatus()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_plugins_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!banner.isNullOrBlank()) {
            item {
                Surface(color = ElectricCyan.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(banner.orEmpty(), color = ElectricCyan, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { pluginsViewModel.clearBanner() }) { Text("OK") }
                    }
                }
            }
        }

        // Plugin Registry Header & Master Switch (Scoped ONLY to YouTube)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CrimsonAlert.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SmartDisplay,
                            contentDescription = "YouTube Plugin Icon",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(ytMeta.name, style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                            Text(
                                "Registry: YouTube Only (${ytMeta.targetPackage})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.youtubePluginEnabled,
                        onCheckedChange = onToggleYoutubePlugin,
                        modifier = Modifier.testTag("youtube_plugin_switch")
                    )
                }

                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TelemetryChip(
                        icon = Icons.Default.Extension,
                        label = if (targetStatus.isPackageInstalled) "App Installed (${targetStatus.installedVersionName})" else targetStatus.deliveryMode,
                        accentColor = if (targetStatus.isPackageInstalled) EmeraldPulse else ElectricCyan
                    )
                    TelemetryChip(
                        icon = Icons.Default.VerifiedUser,
                        label = if (authState.isAuthorized) "Full Studio OAuth Active" else "Studio OAuth Disconnected",
                        accentColor = if (authState.isAuthorized) EmeraldPulse else CrimsonAlert
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(authState.statusDetail, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { pluginsViewModel.connectYouTubeOAuth(context.findActivity(), consentLauncher) },
                        enabled = settings.youtubePluginEnabled && !studioLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.weight(1f).testTag("youtube_oauth_connect_button")
                    ) {
                        Text(if (authState.isAuthorized) "Refresh Full Access" else "Connect YouTube Full Access")
                    }
                    if (authState.isAuthorized) {
                        OutlinedButton(onClick = { pluginsViewModel.disconnectYouTubeOAuth() }) {
                            Text("Disconnect")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ask confirmation before AI launches/edits YouTube", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.youtubeConfirmLaunch,
                        onCheckedChange = onToggleYoutubeConfirmLaunch,
                        modifier = Modifier.testTag("youtube_confirm_switch")
                    )
                }
            }
        }

        // Mode Tabs: Console | Upload | Edit Studio | Captions
        item {
            val tabs = listOf("Console", "Upload", "Edit Studio", "Captions")
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("yt_tab_${label.lowercase().replace(' ', '_')}")
                    )
                }
            }
        }

        if (studioLoading) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricCyan)
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("YouTube Command Console", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.OPEN_HOME, "", settings.youtubePluginEnabled) },
                                enabled = settings.youtubePluginEnabled
                            ) {
                                Icon(Icons.Default.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open YouTube")
                            }
                            FilledTonalButton(
                                onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.SHORTS, "", settings.youtubePluginEnabled) },
                                enabled = settings.youtubePluginEnabled
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shorts")
                            }
                            FilledTonalButton(
                                onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.SUBSCRIPTIONS, "", settings.youtubePluginEnabled) },
                                enabled = settings.youtubePluginEnabled
                            ) {
                                Icon(Icons.Default.Subscriptions, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Subscriptions")
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search YouTube videos or music") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("youtube_search_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.SEARCH, searchQuery, settings.youtubePluginEnabled) },
                            enabled = settings.youtubePluginEnabled && searchQuery.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.fillMaxWidth().testTag("youtube_search_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Search on YouTube")
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = videoUrlOrId,
                                onValueChange = { videoUrlOrId = it },
                                label = { Text("Paste Video URL or ID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.PLAY_VIDEO, videoUrlOrId, settings.youtubePluginEnabled) },
                                enabled = settings.youtubePluginEnabled && videoUrlOrId.isNotBlank()
                            ) { Text("Play") }
                        }
                        val parsedId = YouTubeAppPlugin.extractYouTubeVideoId(videoUrlOrId)
                        if (parsedId != null) {
                            Text("Detected Video ID: $parsedId", style = MaterialTheme.typography.labelSmall, color = EmeraldPulse)
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = channelHandle,
                                onValueChange = { channelHandle = it },
                                label = { Text("Channel @handle") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { pluginsViewModel.executeYouTubeAction(PluginActionCategory.CHANNEL, channelHandle, settings.youtubePluginEnabled) },
                                enabled = settings.youtubePluginEnabled && channelHandle.isNotBlank()
                            ) { Text("Open") }
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("YouTube Creator AI Companion", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "SEO Title, Description & Tags",
                                "YouTube Shorts 60s Script",
                                "Full Video Script & Hooks",
                                "Viral Thumbnail Concept"
                            ).forEach { m ->
                                FilterChip(selected = creatorMode == m, onClick = { creatorMode = m }, label = { Text(m) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = creatorTopic,
                            onValueChange = { creatorTopic = it },
                            label = { Text("Video topic, niche, or YouTube link") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { pluginsViewModel.runYouTubeAiAssist(creatorMode, creatorTopic, settings) },
                            enabled = settings.youtubePluginEnabled && creatorTopic.isNotBlank() && !aiLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate with ZORVEX AI")
                        }
                        if (aiLoading) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricCyan)
                        }
                        if (aiOutput.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(aiOutput, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(aiOutput)) }, modifier = Modifier.weight(1f)) {
                                    Text("Copy")
                                }
                                OutlinedButton(onClick = { pluginsViewModel.shareText(aiOutput) }, modifier = Modifier.weight(1f)) {
                                    Text("Share")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    YouTubeUploadStudioSection(
                        settings = settings,
                        authState = authState,
                        studioLoading = studioLoading,
                        aiLoading = aiLoading,
                        uploadProgress = uploadProgress,
                        pluginsViewModel = pluginsViewModel
                    )
                }
            }

            2 -> {
                item {
                    YouTubeMetadataSettingsEditorSection(
                        settings = settings,
                        authState = authState,
                        channelInfo = channelInfo,
                        myVideos = myVideos,
                        selectedVideo = selectedVideo,
                        studioLoading = studioLoading,
                        aiLoading = aiLoading,
                        pluginsViewModel = pluginsViewModel
                    )
                }
            }

            else -> {
                item {
                    YouTubeCaptionsStudioSection(
                        settings = settings,
                        authState = authState,
                        selectedVideo = selectedVideo,
                        captions = captions,
                        downloadedText = downloadedCaption,
                        studioLoading = studioLoading,
                        aiLoading = aiLoading,
                        pluginsViewModel = pluginsViewModel
                    )
                }
            }
        }

        // Plugin Execution Log
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("YouTube Plugin Activity (${history.size})", style = MaterialTheme.typography.titleMedium)
                if (history.isNotEmpty()) {
                    IconButton(onClick = { pluginsViewModel.clearHistory() }) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear YouTube plugin history", tint = CrimsonAlert)
                    }
                }
            }
        }

        if (history.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No YouTube plugin actions run yet. Connect Full Access to upload videos and edit metadata, settings & captions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(history.take(10), key = { it.id }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(item.title, fontWeight = FontWeight.SemiBold, color = ElectricCyan)
                    Text(item.outputContent, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
