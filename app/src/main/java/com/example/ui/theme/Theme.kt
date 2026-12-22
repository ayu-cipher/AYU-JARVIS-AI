package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = JarvisObsidian,
    primaryContainer = JarvisMidnight,
    onPrimaryContainer = JarvisCyan,
    secondary = JarvisElectricBlue,
    onSecondary = JarvisTextPrimary,
    secondaryContainer = JarvisSurfaceElevated,
    onSecondaryContainer = JarvisTextPrimary,
    tertiary = JarvisPurple,
    onTertiary = JarvisTextPrimary,
    tertiaryContainer = ColorTokens.TertiaryContainer,
    onTertiaryContainer = JarvisPurpleGlow,
    background = JarvisObsidian,
    onBackground = JarvisTextPrimary,
    surface = JarvisDeepSpace,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurfaceCard,
    onSurfaceVariant = JarvisTextSecondary,
    outline = JarvisBorderSubtle,
    outlineVariant = JarvisBorderActive,
    error = JarvisError,
    onError = JarvisTextPrimary
)

private object ColorTokens {
    val TertiaryContainer = androidx.compose.ui.graphics.Color(0xFF261242)
}

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
