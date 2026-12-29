package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.SupportedLanguage
import com.example.core.ensureAndReadAppCheckDebugSecret
import kotlinx.coroutines.launch
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.ChatSendState
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberTelemetry
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@Composable
fun ChatScreen(
    settings: ZorvexSettingsState,
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    messages: List<ChatMessageEntity>,
    sendState: ChatSendState,
    micGranted: Boolean,
    onSelectSession: (Long) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    onSendMessage: (String) -> Unit,
    onVoiceInput: () -> Unit,
    onSelectLanguage: (SupportedLanguage) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedDebugToken by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onVoiceInput()
    }

    LaunchedEffect(messages.size, sendState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Session bar & Language switcher
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                AssistChip(
                    onClick = onNewSession,
                    label = { Text(if (settings.temporaryChatMode) "Temp Mode" else "New Chat") },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("chat_new_session_button")
                )
            }
            items(SupportedLanguage.entries) { lang ->
                FilterChip(
                    selected = settings.language == lang,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(lang.code.uppercase()) }
                )
            }
            if (!settings.temporaryChatMode) {
                items(sessions, key = { it.id }) { session ->
                    FilterChip(
                        selected = session.id == activeSessionId,
                        onClick = { onSelectSession(session.id) },
                        label = { Text(session.title.take(16)) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete chat",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onDeleteSession(session.id) }
                            )
                        }
                    )
                }
            }
        }

        if (settings.temporaryChatMode) {
            Surface(
                color = AmberTelemetry.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Temporary Conversation Mode active — messages will not be saved.",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberTelemetry,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("chat_messages_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && sendState is ChatSendState.Idle) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("ZORVEX Intelligence Ready", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Ask anything in English, বাংলা, or हिन्दी. ZORVEX can also run allowlisted device commands like turning on your flashlight, checking battery telemetry, or launching Study Mode.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(messages, key = { "${it.id}_${it.timestamp}" }) { msg ->
                val isUser = msg.role == "user"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        ),
                        color = if (isUser) ElectricCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isUser) ElectricCyan.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (!msg.toolActionLabel.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Build, contentDescription = null, tint = EmeraldPulse, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = msg.toolActionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPulse
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            when (sendState) {
                ChatSendState.Loading -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                            Text("ZORVEX is thinking...", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        }
                    }
                }
                is ChatSendState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = sendState.partialText,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is ChatSendState.Error -> {
                    item {
                        val isAppCheckError = BuildConfig.DEBUG &&
                            sendState.message.contains("app check", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CrimsonAlert.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CrimsonAlert)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = sendState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrimsonAlert
                                )
                                if (isAppCheckError) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "On a personal phone running a debug APK, copy this device token and add it in Firebase Console → App Check → Apps → Manage debug tokens.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val token = ensureAndReadAppCheckDebugSecret(context)
                                                if (!token.isNullOrBlank()) {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", token))
                                                    copiedDebugToken = true
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("chat_copy_debug_token")
                                    ) {
                                        Text(if (copiedDebugToken) "Debug Token Copied" else "Copy Phone Debug Token")
                                    }
                                }
                            }
                        }
                    }
                }
                ChatSendState.Idle -> {}
            }
        }

        // Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (micGranted) onVoiceInput() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("chat_mic_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice prompt", tint = ElectricCyan)
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Message ZORVEX...") },
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Send message", tint = ElectricCyan)
                }
            }
        }
    }
}
