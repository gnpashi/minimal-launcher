@file:OptIn(ExperimentalTextApi::class)

package com.minimal.launcher.ui

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.minimal.launcher.R
import com.minimal.launcher.settings.UiPrefs

/** Rubik (variable, Hebrew + Latin), SIL Open Font License — see licenses/Rubik-OFL.txt. */
val Rubik = FontFamily(
    Font(R.font.rubik, weight = FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.rubik, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.rubik, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

/** Monochrome + one accent. Hierarchy comes from opacity, not color. */
@Immutable
data class Palette(val fg: Color, val accent: Color, val scrim: Color, val light: Boolean) {
    val secondary: Color get() = fg.copy(alpha = 0.55f)
    val faint: Color get() = fg.copy(alpha = 0.32f)
    val error: Color get() = if (light) Color(0xFFC62828) else Color(0xFFEF9A9A)

    companion object {
        val Default = Palette(fg = Color.White, accent = Color(0xFFFFC27A), scrim = Color.Black, light = false)

        /** Accent and text color from the current wallpaper, per the settings. */
        fun fromWallpaper(context: Context, prefs: UiPrefs): Palette {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Default
            val colors = runCatching {
                WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
            val wallpaperIsLight = colors != null && colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
            // A strong dim turns a light wallpaper dark again.
            val light = prefs.adaptiveText && wallpaperIsLight && prefs.dim < 0.35f
            val accent = when {
                !prefs.wallpaperAccent -> if (light) Color(0xFF9A5B00) else Default.accent
                light -> dynamicLightColorScheme(context).primary
                else -> dynamicDarkColorScheme(context).primary
            }
            return if (light) Palette(Color(0xFF141414), accent, Color.White, light = true)
            else Palette(Color.White, accent, Color.Black, light = false)
        }
    }
}

val LocalPalette = staticCompositionLocalOf { Palette.Default }

private fun Typography.withFont(font: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = font),
    displayMedium = displayMedium.copy(fontFamily = font),
    displaySmall = displaySmall.copy(fontFamily = font),
    headlineLarge = headlineLarge.copy(fontFamily = font),
    headlineMedium = headlineMedium.copy(fontFamily = font),
    headlineSmall = headlineSmall.copy(fontFamily = font),
    titleLarge = titleLarge.copy(fontFamily = font),
    titleMedium = titleMedium.copy(fontFamily = font),
    titleSmall = titleSmall.copy(fontFamily = font),
    bodyLarge = bodyLarge.copy(fontFamily = font),
    bodyMedium = bodyMedium.copy(fontFamily = font),
    bodySmall = bodySmall.copy(fontFamily = font),
    labelLarge = labelLarge.copy(fontFamily = font),
    labelMedium = labelMedium.copy(fontFamily = font),
    labelSmall = labelSmall.copy(fontFamily = font),
)

@Composable
fun LauncherTheme(palette: Palette = Palette.Default, content: @Composable () -> Unit) {
    val scheme = if (palette.light) {
        lightColorScheme(primary = palette.accent, background = Color.Transparent, surface = Color(0xFFF7F7F7), onSurface = palette.fg)
    } else {
        darkColorScheme(primary = palette.accent, background = Color.Transparent, surface = Color(0xFF1A1A1A), onSurface = palette.fg)
    }
    MaterialTheme(colorScheme = scheme, typography = Typography().withFont(Rubik)) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalTextStyle provides TextStyle(fontFamily = Rubik, color = palette.fg),
            content = content,
        )
    }
}
