package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AssistantState
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisPurpleGlow
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated circular JARVIS AI Arc-Reactor core reacting in real time to assistant state
 * (idle, wake listening, live listening, processing, speaking, paused, error) and audio amplitude.
 */
@Composable
fun JarvisCoreCanvas(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_core")
    val spinFast by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_fast"
    )
    val spinSlow by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_slow"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.LISTENING, AssistantState.SPEAKING -> 750
                    AssistantState.PROCESSING, AssistantState.CONNECTING -> 600
                    else -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "smooth_amp"
    )

    val (primaryColor, secondaryColor, centerLabel) = when (state) {
        AssistantState.IDLE -> Triple(JarvisCyan.copy(alpha = 0.8f), JarvisElectricBlue, "STANDBY")
        AssistantState.CONNECTING -> Triple(JarvisElectricBlue, JarvisPurple, "LINKING")
        AssistantState.WAKE_LISTENING -> Triple(JarvisCyan, JarvisElectricBlue, "WAKE READY")
        AssistantState.LISTENING -> Triple(JarvisCyan, Color(0xFF00FFB3), "LISTENING")
        AssistantState.PROCESSING -> Triple(JarvisPurpleGlow, JarvisCyan, "THINKING")
        AssistantState.SPEAKING -> Triple(JarvisPurple, JarvisCyan, "SPEAKING")
        AssistantState.PAUSED -> Triple(JarvisWarning, JarvisElectricBlue, "PAUSED")
        AssistantState.ERROR -> Triple(JarvisError, JarvisPurple, "ALERT")
    }

    val speedFactor = when (state) {
        AssistantState.PROCESSING, AssistantState.CONNECTING -> 2.1f
        AssistantState.SPEAKING -> 1.5f
        AssistantState.LISTENING -> 1.3f
        AssistantState.PAUSED -> 0.25f
        else -> 0.7f
    }

    val interactiveModifier = if (onTap != null) {
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "JARVIS Core, status $centerLabel. Tap to toggle assistant." }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = primaryColor),
                role = Role.Button,
                onClick = onTap
            )
    } else {
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "JARVIS Core, status $centerLabel" }
    }

    Box(modifier = interactiveModifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.44f
            val ampExpand = smoothAmp * (size.minDimension * 0.065f)

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.24f + smoothAmp * 0.18f),
                        secondaryColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.24f * breathe
                ),
                center = center,
                radius = baseRadius * 1.24f * breathe
            )

            // Radial tick marks around outer HUD ring
            val tickCount = 60
            val outerTickR = baseRadius * 1.02f
            for (i in 0 until tickCount) {
                val angleDeg = i * (360f / tickCount) + spinSlow * 0.2f * speedFactor
                val angleRad = angleDeg * PI / 180.0
                val isMajor = i % 5 == 0
                val innerTickR = if (isMajor) outerTickR - 14.dp.toPx() else outerTickR - 7.dp.toPx()
                val p1 = Offset(
                    center.x + (cos(angleRad) * innerTickR).toFloat(),
                    center.y + (sin(angleRad) * innerTickR).toFloat()
                )
                val p2 = Offset(
                    center.x + (cos(angleRad) * outerTickR).toFloat(),
                    center.y + (sin(angleRad) * outerTickR).toFloat()
                )
                drawLine(
                    color = if (isMajor) primaryColor.copy(alpha = 0.72f) else secondaryColor.copy(alpha = 0.3f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 2.5f else 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Outer rotating segmented arc ring
            val ringR1 = baseRadius * 0.88f + ampExpand * 0.45f
            rotate(degrees = spinFast * speedFactor, pivot = center) {
                val arcSize = Size(ringR1 * 2f, ringR1 * 2f)
                val topLeft = Offset(center.x - ringR1, center.y - ringR1)
                for (seg in 0..2) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.9f),
                        startAngle = seg * 120f + 12f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating mid ring
            val ringR2 = baseRadius * 0.72f + ampExpand * 0.65f
            rotate(degrees = spinSlow * speedFactor, pivot = center) {
                val arcSize = Size(ringR2 * 2f, ringR2 * 2f)
                val topLeft = Offset(center.x - ringR2, center.y - ringR2)
                for (seg in 0..3) {
                    drawArc(
                        color = secondaryColor.copy(alpha = 0.75f),
                        startAngle = seg * 90f + 10f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Voice-reactive radial waveform bars
            val barCount = 36
            val waveBaseR = baseRadius * 0.56f
            for (i in 0 until barCount) {
                val angle = i * (360f / barCount) + (if (state == AssistantState.SPEAKING) spinFast * 0.5f else 0f)
                val rad = angle * PI / 180.0
                val harmonic = ((sin(angle * 3.0 * PI / 180.0 + spinFast * 0.08f) + 1.0) / 2.0).toFloat()
                val activeBoost = when (state) {
                    AssistantState.LISTENING, AssistantState.SPEAKING -> 0.25f + smoothAmp * 0.95f * (0.45f + harmonic * 0.55f)
                    AssistantState.PROCESSING, AssistantState.CONNECTING -> 0.28f * harmonic
                    AssistantState.WAKE_LISTENING -> 0.14f * harmonic
                    else -> 0.05f
                }
                val barLen = (4.dp.toPx() + activeBoost * 20.dp.toPx())
                val start = Offset(
                    center.x + (cos(rad) * waveBaseR).toFloat(),
                    center.y + (sin(rad) * waveBaseR).toFloat()
                )
                val end = Offset(
                    center.x + (cos(rad) * (waveBaseR + barLen)).toFloat(),
                    center.y + (sin(rad) * (waveBaseR + barLen)).toFloat()
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(primaryColor, secondaryColor.copy(alpha = 0.45f)),
                        start = start,
                        end = end
                    ),
                    start = start,
                    end = end,
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Inner obsidian glass core
            val coreR = baseRadius * 0.49f * (0.97f + smoothAmp * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.25f),
                        JarvisObsidian.copy(alpha = 0.92f)
                    ),
                    center = center,
                    radius = coreR
                ),
                center = center,
                radius = coreR
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.72f),
                center = center,
                radius = coreR,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "JARVIS",
                style = MaterialTheme.typography.headlineMedium,
                color = primaryColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextSecondary
            )
        }
    }
}
