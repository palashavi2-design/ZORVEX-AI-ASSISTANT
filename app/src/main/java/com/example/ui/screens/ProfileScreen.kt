package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AiPersonality
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.CloudProfileUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    settings: ZorvexSettingsState,
    userEmail: String,
    userPhotoUrl: String?,
    cloudProfileState: CloudProfileUiState,
    syncMessage: String?,
    memoryCount: Int,
    routineCount: Int,
    onSelectPersonality: (AiPersonality) -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var role by remember(settings.userRole) { mutableStateOf(settings.userRole) }
    var customInstructions by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }
    var savedBanner by remember { mutableStateOf(false) }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_zorvex_avatar_1798455583548)
    } else {
        null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        model = userPhotoUrl ?: R.drawable.img_zorvex_avatar_1798455583548,
                        contentDescription = "Google Account Profile Avatar",
                        placeholder = previewPainter ?: painterResource(R.drawable.img_zorvex_avatar_1798455583548),
                        error = painterResource(R.drawable.img_zorvex_avatar_1798455583548),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(settings.userName, style = MaterialTheme.typography.headlineMedium, color = ElectricCyan)
                    if (userEmail.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Verified Google Account",
                                tint = EmeraldPulse,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPulse
                            )
                        }
                    }
                    Text(settings.userRole, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Memories: $memoryCount • Routines: $routineCount • AI Calls: ${settings.aiRequestsCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPulse
                    )
                    Spacer(Modifier.height(6.dp))
                    val cloudLabel = when (cloudProfileState) {
                        CloudProfileUiState.Loading -> "Cloud Profile: Syncing…"
                        is CloudProfileUiState.Success -> "Cloud Profile: Connected"
                        is CloudProfileUiState.Error -> "Cloud Profile: ${cloudProfileState.message}"
                    }
                    Text(
                        text = cloudLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cloudProfileState is CloudProfileUiState.Error) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!syncMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(syncMessage, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Assistant Personality", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiPersonality.entries.forEach { p ->
                        FilterChip(
                            selected = settings.personality == p,
                            onClick = { onSelectPersonality(p) },
                            label = { Text(p.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    settings.personality.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Operator Identity & Instructions", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; savedBanner = false },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it; savedBanner = false },
                    label = { Text("Role / Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = customInstructions,
                    onValueChange = { customInstructions = it; savedBanner = false },
                    label = { Text("Custom ZORVEX Instructions") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveProfile(name, role, customInstructions)
                        savedBanner = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Save Profile & Instructions")
                }
                if (savedBanner) {
                    Spacer(Modifier.height(6.dp))
                    Text("Profile updated!", style = MaterialTheme.typography.labelMedium, color = EmeraldPulse)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Google Session", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (userEmail.isNotBlank()) "Signed in as $userEmail" else "Authenticated with Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.auth_sign_out))
                }
            }
        }
    }
}
