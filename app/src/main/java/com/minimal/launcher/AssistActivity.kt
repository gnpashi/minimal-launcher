package com.minimal.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.minimal.launcher.settings.UiSettings
import com.minimal.launcher.system.LauncherAccessibilityService
import com.minimal.launcher.system.ScreenReader
import com.minimal.launcher.ui.AgentOverlay
import com.minimal.launcher.ui.LauncherTheme
import com.minimal.launcher.ui.Palette
import com.minimal.launcher.ui.WindowBlur

/**
 * Opened by the system assist gesture when Minimal is the default digital assistant.
 * A translucent chat panel over the current app; the accessibility service (if enabled)
 * reads that app's screen first so it can be attached to the question.
 */
class AssistActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UiSettings.init(this)
        WindowBlur.apply(window, UiSettings.state.value.blur)
        if (savedInstanceState == null) {
            viewModel.attachScreen(LauncherAccessibilityService.instance?.let { ScreenReader.capture(it) })
        }
        setContent {
            val prefs by UiSettings.state.collectAsState()
            // The overlay sits over an arbitrary app, so it keeps the dark palette for contrast.
            val palette = remember(prefs) { Palette.fromWallpaper(this, prefs.copy(adaptiveText = false)) }
            LauncherTheme(palette) {
                AgentOverlay(viewModel, onClose = ::finish)
            }
        }
    }
}
