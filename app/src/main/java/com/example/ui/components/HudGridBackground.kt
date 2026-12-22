package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisMidnight
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisSurfaceCard

/**
 * Full-bleed futuristic backdrop combining our generated radial HUD art with a live animated
 * subtle cyber grid and ambient radial glow.
 */
@Composable
fun HudGridBackground(
    modifier: Modifier = Modifier,
    showHeroArt: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "hud_bg")
    val gridShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "grid_shift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(JarvisObsidian, JarvisMidnight.copy(alpha = 0.72f), JarvisObsidian)
                )
            )
    ) {
        if (showHeroArt) {
            Image(
                painter = painterResource(id = R.drawable.bg_jarvis_hud),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 56.dp.toPx()
            val yOffset = gridShift * step

            // Ambient cyan/purple atmospheric glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(JarvisCyan.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.34f),
                    radius = size.minDimension * 0.75f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.minDimension * 0.75f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(JarvisPurple.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                    radius = size.minDimension * 0.6f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.82f),
                radius = size.minDimension * 0.6f
            )

            // Crisp micro grid lines
            val lineColor = JarvisElectricBlue.copy(alpha = 0.075f)
            var x = 0f
            while (x <= size.width) {
                drawLine(
                    color = lineColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = -step + yOffset
            while (y <= size.height) {
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }
        }

        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = JarvisBorderSubtle,
    cornerRadius: Dp = 18.dp,
    containerColor: Color = JarvisSurfaceCard,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
        content = content
    )
}
