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

/**
 * Custom 3D metallic Z symbol inside a futuristic holographic AI Core with electric blue and cyan RGB halo.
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

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "ZORVEX 3D metallic Z AI Core logo" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2f, h / 2f)
        val r = this.size.minDimension / 2f
        val effectivePulse = if (animated) pulse else 1f
        val effectiveSpin = if (animated) spin else 0f

        // Deep black rounded-square core backdrop
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0A1428), Color(0xFF03050B)),
                center = c,
                radius = r
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(r * 0.44f, r * 0.44f)
        )

        // Holographic RGB aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ElectricCyan.copy(alpha = 0.34f * effectivePulse),
                    CobaltBlue.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = c,
                radius = r * 0.96f
            ),
            radius = r * 0.96f,
            center = c
        )

        // Outer rotating RGB reactor sweep
        rotate(degrees = effectiveSpin, pivot = c) {
            drawRoundRect(
                brush = Brush.sweepGradient(
                    colors = listOf(ElectricCyan, CobaltBlue, PlasmaViolet, BrightCyan, ElectricCyan),
                    center = c
                ),
                topLeft = Offset(w * 0.06f, h * 0.06f),
                size = Size(w * 0.88f, h * 0.88f),
                cornerRadius = CornerRadius(r * 0.40f, r * 0.40f),
                style = Stroke(width = 2.6.dp.toPx())
            )
        }

        // Inner reactor ring
        drawCircle(
            color = accent.copy(alpha = 0.55f),
            radius = r * 0.68f,
            center = c,
            style = Stroke(width = 1.4.dp.toPx())
        )

        // 3D Metallic Z shadow layer
        val left = w * 0.27f
        val right = w * 0.73f
        val top = h * 0.27f
        val bottom = h * 0.73f

        val shadowPath = Path().apply {
            moveTo(left + 3.dp.toPx(), top + 3.dp.toPx())
            lineTo(right + 3.dp.toPx(), top + 3.dp.toPx())
            lineTo(left + 3.dp.toPx(), bottom + 3.dp.toPx())
            lineTo(right + 3.dp.toPx(), bottom + 3.dp.toPx())
        }
        drawPath(
            path = shadowPath,
            color = Color(0xFF001A33),
            style = Stroke(width = r * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Bevel)
        )

        // Main chrome / titanium bevel Z
        val zPath = Path().apply {
            moveTo(left, top)
            lineTo(right, top)
            lineTo(left, bottom)
            lineTo(right, bottom)
        }
        drawPath(
            path = zPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE9F8FF), ElectricCyan, Color(0xFF8DB4DF), CobaltBlue, BrightCyan),
                start = Offset(left, top),
                end = Offset(right, bottom)
            ),
            style = Stroke(width = r * 0.21f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )

        // Specular electric highlight
        drawPath(
            path = zPath,
            color = Color.White.copy(alpha = 0.65f),
            style = Stroke(width = r * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Miter)
        )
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
