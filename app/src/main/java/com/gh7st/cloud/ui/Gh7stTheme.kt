package com.gh7st.cloud.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GhColors {
    val Night = Color(0xFF0B0E12)
    val Surface = Color(0xFF151A21)
    val SurfaceRaised = Color(0xFF1C232D)
    val Line = Color(0xFF29323D)
    val Lime = Color(0xFFC4F06A)
    val Cyan = Color(0xFF79DCE0)
    val Text = Color(0xFFF1F4F6)
    val Muted = Color(0xFF929DA9)
    val Red = Color(0xFFFF7777)
    val Amber = Color(0xFFFFC66D)
    val LightBackground = Color(0xFFF3F5F2)
    val LightSurface = Color(0xFFFFFFFF)
    val LightText = Color(0xFF182027)
    val LightMuted = Color(0xFF65717D)
}

@Composable
fun Gh7stTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = GhColors.Lime,
            secondary = GhColors.Cyan,
            background = GhColors.Night,
            surface = GhColors.Surface,
            onPrimary = Color(0xFF18210B),
            onSecondary = Color(0xFF082024),
            onBackground = GhColors.Text,
            onSurface = GhColors.Text,
            error = GhColors.Red
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF466D12),
            secondary = Color(0xFF187D83),
            background = GhColors.LightBackground,
            surface = GhColors.LightSurface,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = GhColors.LightText,
            onSurface = GhColors.LightText,
            error = Color(0xFFB3261E)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
