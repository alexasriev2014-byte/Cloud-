package com.gh7st.cloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GhColors {
    val Night = Color(0xFF050A14)
    val Surface = Color(0xFF0B1524)
    val SurfaceRaised = Color(0xFF12243A)
    val SurfaceElevated = Color(0xFF192F49)
    val Line = Color(0xFF24425F)
    // Kept as Lime for source compatibility with existing screens.
    val Lime = Color(0xFF48C8FF)
    val Cyan = Color(0xFF9CEBFF)
    val Blue = Color(0xFF1676D2)
    val Text = Color(0xFFF3F8FF)
    val Muted = Color(0xFF9BB0C8)
    val Red = Color(0xFFFF718B)
    val Amber = Color(0xFFFFC66D)
    val Green = Color(0xFF62E6B5)
    val LightBackground = Color(0xFFF2F7FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceRaised = Color(0xFFE8F1F9)
    val LightText = Color(0xFF10223A)
    val LightMuted = Color(0xFF5C718A)
    val LightLine = Color(0xFFD5E3F0)
}

@Composable
fun Gh7stTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = GhColors.Lime,
            onPrimary = Color(0xFF041322),
            primaryContainer = Color(0xFF123D5C),
            onPrimaryContainer = Color(0xFFDDF7FF),
            secondary = GhColors.Cyan,
            onSecondary = Color(0xFF06202A),
            secondaryContainer = Color(0xFF153B50),
            onSecondaryContainer = Color(0xFFD8F5FF),
            tertiary = GhColors.Green,
            background = GhColors.Night,
            surface = GhColors.Surface,
            surfaceVariant = GhColors.SurfaceRaised,
            onSurface = GhColors.Text,
            onSurfaceVariant = GhColors.Muted,
            outline = GhColors.Line,
            outlineVariant = Color(0xFF1B3047),
            onBackground = GhColors.Text,
            error = GhColors.Red
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF087FBD),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD8F1FF),
            onPrimaryContainer = Color(0xFF07304B),
            secondary = Color(0xFF087F9B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD9F5FA),
            onSecondaryContainer = Color(0xFF073640),
            tertiary = Color(0xFF087C62),
            background = GhColors.LightBackground,
            surface = GhColors.LightSurface,
            surfaceVariant = GhColors.LightSurfaceRaised,
            onSurface = GhColors.LightText,
            onSurfaceVariant = GhColors.LightMuted,
            outline = GhColors.LightLine,
            outlineVariant = Color(0xFFE1EAF2),
            onBackground = GhColors.LightText,
            error = Color(0xFFB3264B)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
