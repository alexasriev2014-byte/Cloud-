package com.gh7st.cloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GhColors {
    val Night = Color(0xFF050A14)
    val Surface = Color(0xFF0D1727)
    val SurfaceRaised = Color(0xFF16263B)
    val Line = Color(0xFF263D58)
    // Kept as Lime for source compatibility; the refreshed brand uses electric blue.
    val Lime = Color(0xFF46BFFF)
    val Cyan = Color(0xFF83E8FF)
    val Text = Color(0xFFF1F7FF)
    val Muted = Color(0xFF91A6BF)
    val Red = Color(0xFFFF718B)
    val Amber = Color(0xFFFFC66D)
    val LightBackground = Color(0xFFF1F6FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightText = Color(0xFF10223A)
    val LightMuted = Color(0xFF5C718A)
}

@Composable
fun Gh7stTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = GhColors.Lime,
            secondary = GhColors.Cyan,
            background = GhColors.Night,
            surface = GhColors.Surface,
            onPrimary = Color(0xFF041322),
            onSecondary = Color(0xFF06202A),
            onBackground = GhColors.Text,
            onSurface = GhColors.Text,
            error = GhColors.Red
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF087FBD),
            secondary = Color(0xFF087F9B),
            background = GhColors.LightBackground,
            surface = GhColors.LightSurface,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = GhColors.LightText,
            onSurface = GhColors.LightText,
            error = Color(0xFFB3264B)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
