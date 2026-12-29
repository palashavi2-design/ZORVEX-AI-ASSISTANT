package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.AssistantState
import com.example.core.PermissionStatusSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.ZorvexMetallicZEmblem
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.VoidBlack

private data class OnboardingPage(
    val title: String,
    val subtitle: String,
    val highlights: List<String>
)

@Composable
fun OnboardingScreen(
    permissions: PermissionStatusSnapshot,
    onRefreshPermissions: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onComplete: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissions()
    }

    val pages = remember {
        listOf(
            OnboardingPage(
                title = "Meet ZORVEX AI",
                subtitle = "Beyond Intelligence. Your futuristic JARVIS command core powered by Gemini.",
                highlights = listOf(
                    "Real-time voice & Gemini Live conversations in English, বাংলা & हिन्दी",
                    "Movable Floating Assistant with reactive RGB edge lighting",
                    "User-controlled encrypted memory & device automation routines"
                )
            ),
            OnboardingPage(
                title = "Creative & Editing Studios",
                subtitle = "Generate art, storyboards, and edit videos with Media3 on-device.",
                highlights = listOf(
                    "AI Image Studio: Text-to-Image, Image-to-Image, Style Transfer & BG Removal",
                    "AI Video Studio: 5s–120s storyboards with 10,000-char prompt & MP4 assembly",
                    "CapCut-Inspired Editing Studio: Multi-track timeline, FX, Audio, & 1080p/4K Export"
                )
            ),
            OnboardingPage(
                title = "Privacy & Explicit Permissions",
                subtitle = "You are always in control. Sensitive actions ask confirmation and indicators stay visible.",
                highlights = listOf(
                    "Microphone & Camera are only active when explicitly enabled or tapped",
                    "Notification Listener filters OTPs/passwords locally before AI summary",
                    "6 Standalone Tools: Code Studio, PDF Studio, QR, Translator, Math & Study AI"
                )
            )
        )
    }

    val current = pages[pageIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VoidBlack, DeepNavy, VoidBlack)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("onboarding_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step ${pageIndex + 1} of ${pages.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }

            Spacer(Modifier.height(16.dp))

            ZorvexMetallicZEmblem(
                size = 116.dp,
                assistantState = when (pageIndex) {
                    0 -> AssistantState.LISTENING
                    1 -> AssistantState.THINKING
                    else -> AssistantState.SPEAKING
                }
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = current.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ElectricCyan,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = current.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                current.highlights.forEachIndexed { idx, line ->
                    val icon = when (pageIndex) {
                        0 -> Icons.Default.Mic
                        1 -> if (idx == 2) Icons.Default.VideoLibrary else Icons.Default.AutoAwesome
                        else -> if (idx == 2) Icons.Default.Build else Icons.Default.Security
                    }
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(icon, contentDescription = null, tint = ElectricCyan)
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (pageIndex == 2) {
                Spacer(Modifier.height(14.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Quick Permission Setup (Optional)", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Mic: ${if (permissions.microphoneGranted) "Granted" else "Not granted"} • Camera: ${if (permissions.cameraGranted) "Granted" else "Not granted"} • Overlay: ${if (permissions.overlayGranted) "Granted" else "Not granted"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (permissions.microphoneGranted && permissions.cameraGranted) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.RECORD_AUDIO,
                                        Manifest.permission.CAMERA
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mic & Camera")
                        }
                        OutlinedButton(
                            onClick = onOpenOverlaySettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Overlay")
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pageIndex > 0) {
                    OutlinedButton(
                        onClick = { pageIndex -= 1 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (pageIndex < pages.lastIndex) {
                            pageIndex += 1
                        } else {
                            onComplete()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_next_button")
                ) {
                    Text(if (pageIndex < pages.lastIndex) "Next" else "Launch ZORVEX")
                }
            }
        }
    }
}
