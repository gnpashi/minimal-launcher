package com.minimal.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.minimal.launcher.system.LauncherAccessibilityService
import com.minimal.launcher.system.ScreenReader
import com.minimal.launcher.ui.AgentOverlay
import com.minimal.launcher.ui.LauncherTheme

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
        if (savedInstanceState == null) {
            viewModel.attachScreen(LauncherAccessibilityService.instance?.let { ScreenReader.capture(it) })
        }
        setContent {
            LauncherTheme {
                AgentOverlay(viewModel, onClose = ::finish)
            }
        }
    }
}
