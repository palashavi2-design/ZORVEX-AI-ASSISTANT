package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AssistantState
import com.example.ui.theme.BrightCyan
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.PlasmaViolet
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ZorvexCoreOrb(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    orbSize: Dp = 180.dp,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "core_orb")
    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == AssistantState.THINKING) 2200 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_rot"
    )
    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == AssistantState.THINKING) 1700 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_rot"
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = tween(120),
        label = "amp"
    )

    val primaryCoreColor by animateColorAsState(
        targetValue = when (state) {
            AssistantState.IDLE -> CobaltBlue
            AssistantState.WAKE_DETECTED -> BrightCyan
            AssistantState.LISTENING -> ElectricCyan
            AssistantState.THINKING -> PlasmaViolet
            AssistantState.SPEAKING -> EmeraldPulse
            AssistantState.ERROR -> CrimsonAlert
        },
        label = "core_color"
    )

    Box(
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "ZORVEX AI Core, status ${state.label}" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val pulseScale = when (state) {
                AssistantState.LISTENING -> 0.85f + smoothAmp * 0.15f
                AssistantState.SPEAKING -> breathe * 0.96f
                AssistantState.WAKE_DETECTED -> 1.0f
                else -> breathe * 0.92f
            }

            // Outer ambient holographic halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryCoreColor.copy(alpha = 0.36f),
                        primaryCoreColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * pulseScale
                ),
                radius = maxRadius,
                center = center
            )

            // Outer segmented orbital ring
            rotate(degrees = slowRotation, pivot = center) {
                val rOuter = maxRadius * 0.84f
                drawArc(
                    color = primaryCoreColor.copy(alpha = 0.85f),
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - rOuter, center.y - rOuter),
                    size = Size(rOuter * 2, rOuter * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = ElectricCyan.copy(alpha = 0.7f),
                    startAngle = 180f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(center.x - rOuter, center.y - rOuter),
                    size = Size(rOuter * 2, rOuter * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Inner counter-rotating reactor ring
            rotate(degrees = counterRotation, pivot = center) {
                val rMid = maxRadius * 0.65f
                drawArc(
                    color = BrightCyan.copy(alpha = 0.9f),
                    startAngle = 35f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(center.x - rMid, center.y - rMid),
                    size = Size(rMid * 2, rMid * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = primaryCoreColor,
                    startAngle = 215f,
                    sweepAngle = 85f,
                    useCenter = false,
                    topLeft = Offset(center.x - rMid, center.y - rMid),
                    size = Size(rMid * 2, rMid * 2),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Central neural sphere
            val rCore = maxRadius * 0.42f * pulseScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, primaryCoreColor, primaryCoreColor.copy(alpha = 0.25f)),
                    center = center,
                    radius = rCore
                ),
                radius = rCore,
                center = center
            )

            // Inner crisp wireframe ring
            drawCircle(
                color = BrightCyan.copy(alpha = 0.6f),
                radius = maxRadius * 0.46f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
fun VoiceWaveformVisualizer(
    amplitude: Float,
    state: AssistantState,
    modifier: Modifier = Modifier,
    barCount: Int = 18
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val activeColor = when (state) {
        AssistantState.LISTENING -> ElectricCyan
        AssistantState.SPEAKING -> EmeraldPulse
        AssistantState.THINKING -> PlasmaViolet
        AssistantState.ERROR -> CrimsonAlert
        else -> CobaltBlue
    }

    Canvas(modifier = modifier.height(36.dp)) {
        val barWidth = (size.width / (barCount * 1.8f)).coerceAtLeast(3.dp.toPx())
        val gap = (size.width - barCount * barWidth) / (barCount - 1).coerceAtLeast(1)
        val centerY = size.height / 2f
        val energy = when (state) {
            AssistantState.LISTENING -> (0.28f + amplitude * 0.72f)
            AssistantState.SPEAKING -> 0.75f
            AssistantState.THINKING -> 0.48f
            AssistantState.WAKE_DETECTED -> 0.65f
            else -> 0.14f
        }

        for (i in 0 until barCount) {
            val norm = (i.toFloat() / barCount) * 2f * PI.toFloat()
            val wave = ((sin(phase + norm * 2f) + 1f) / 2f)
            val centerBias = 1f - kotlin.math.abs((i - barCount / 2f) / (barCount / 2f)) * 0.45f
            val h = (size.height * (0.16f + wave * energy * centerBias)).coerceIn(4.dp.toPx(), size.height)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = activeColor.copy(alpha = 0.55f + 0.45f * centerBias),
                topLeft = Offset(x, centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.76f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun TelemetryChip(
    icon: ImageVector,
    label: String,
    accentColor: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ZorvexTopBar(
    title: String,
    subtitle: String? = null,
    micMuted: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenFloating: () -> Unit,
    showMenuButton: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
                    )
                )
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showMenuButton) {
            IconButton(onClick = onOpenDrawer) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Open navigation menu",
                    tint = ElectricCyan
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onOpenFloating) {
            Icon(
                imageVector = Icons.Outlined.BubbleChart,
                contentDescription = "Open Floating AI Mode",
                tint = BrightCyan
            )
        }
        IconButton(onClick = onToggleMute) {
            Icon(
                imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone",
                tint = if (micMuted) CrimsonAlert else EmeraldPulse
            )
        }
    }
}
