package com.minimal.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Dim = Color.White.copy(alpha = 0.55f)

/** Notification badge. */
val Accent = Color(0xFFFFB74D)

@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            background = Color.Transparent,
            surface = Color(0xFF1A1A1A),
            onSurface = Color.White,
        ),
        content = content,
    )
}
