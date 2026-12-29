package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AssistantState
import com.example.ui.theme.BrightCyan
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.PlasmaViolet

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R

/**
 * Upgraded 3D titanium Z symbol inside a futuristic holographic AI Core with electric blue and cyan RGB halo.
 */
@Composable
fun ZorvexMetallicZEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    assistantState: AssistantState = AssistantState.IDLE,
    animated: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "zorvex_z_emblem")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_spin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )
    val accent by animateColorAsState(
        targetValue = when (assistantState) {
            AssistantState.LISTENING -> ElectricCyan
            AssistantState.THINKING -> PlasmaViolet
            AssistantState.SPEAKING -> EmeraldPulse
            AssistantState.ERROR -> CrimsonAlert
            AssistantState.WAKE_DETECTED -> BrightCyan
            AssistantState.IDLE -> CobaltBlue
        },
        label = "emblem_accent"
    )

    val cornerShape = RoundedCornerShape(size * 0.24f)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.ic_zorvex_logo_pro_1798536177344)
    } else null

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ZORVEX 3D metallic Z AI Core logo" },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = R.drawable.ic_zorvex_logo_pro_1798536177344,
            contentDescription = null,
            placeholder = previewPainter,
            error = painterResource(R.drawable.ic_zorvex_logo_pro_1798536177344),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.055f)
                .clip(cornerShape)
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val c = Offset(w / 2f, h / 2f)
            val r = this.size.minDimension / 2f
            val effectivePulse = if (animated) pulse else 1f
            val effectiveSpin = if (animated) spin else 0f

            // Ambient RGB aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.22f * effectivePulse),
                        Color.Transparent
                    ),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )

            // Outer rotating RGB reactor frame
            rotate(degrees = effectiveSpin, pivot = c) {
                drawRoundRect(
                    brush = Brush.sweepGradient(
                        colors = listOf(ElectricCyan, CobaltBlue, PlasmaViolet, BrightCyan, ElectricCyan),
                        center = c
                    ),
                    topLeft = Offset(w * 0.04f, h * 0.04f),
                    size = Size(w * 0.92f, h * 0.92f),
                    cornerRadius = CornerRadius(r * 0.44f, r * 0.44f),
                    style = Stroke(width = 2.4.dp.toPx())
                )
            }
        }
    }
}

/**
 * Optional on-screen visual RGB edge lighting inspired by futuristic voice assistants.
 * Pure visual border overlay inside the app window.
 */
@Composable
fun RgbEdgeLightingOverlay(
    enabled: Boolean,
    assistantState: AssistantState,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val isActive = assistantState != AssistantState.IDLE
    val transition = rememberInfiniteTransition(label = "rgb_edge")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 2200 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rgb_angle"
    )
    val glowAlpha = when (assistantState) {
        AssistantState.LISTENING -> 0.85f
        AssistantState.THINKING -> 0.90f
        AssistantState.SPEAKING -> 0.85f
        AssistantState.ERROR -> 0.95f
        AssistantState.WAKE_DETECTED -> 0.90f
        AssistantState.IDLE -> 0.28f
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colors = when (assistantState) {
                AssistantState.ERROR -> listOf(CrimsonAlert, Color(0xFFFF6E40), CrimsonAlert)
                AssistantState.SPEAKING -> listOf(EmeraldPulse, ElectricCyan, BrightCyan, EmeraldPulse)
                AssistantState.THINKING -> listOf(PlasmaViolet, ElectricCyan, CobaltBlue, BrightCyan, PlasmaViolet)
                else -> listOf(ElectricCyan, CobaltBlue, BrightCyan, PlasmaViolet, ElectricCyan)
            }
            val shift = (angle / 360f) * size.width
            val brush = Brush.linearGradient(
                colors = colors,
                start = Offset(shift - size.width * 0.4f, 0f),
                end = Offset(shift + size.width * 0.8f, size.height)
            )
            val strokePx = (if (isActive) 4.dp else 2.dp).toPx()
            drawRoundRect(
                brush = brush,
                alpha = glowAlpha,
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = strokePx)
            )
        }
    }
}
