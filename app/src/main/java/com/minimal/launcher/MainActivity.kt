package com.minimal.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import com.minimal.launcher.settings.UiSettings
import com.minimal.launcher.ui.LauncherScreen
import com.minimal.launcher.ui.LauncherTheme
import com.minimal.launcher.ui.Palette
import com.minimal.launcher.ui.WindowBlur

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A launcher never "goes back" anywhere; back only clears the bar.
        onBackPressedDispatcher.addCallback(this) { viewModel.onBack() }
        UiSettings.init(this)
        handleIntent(intent)
        setContent {
            val prefs by UiSettings.state.collectAsState()
            // Re-read wallpaper colors on every resume (the wallpaper may have changed meanwhile).
            val palette = remember(prefs, viewModel.resumeTick) { Palette.fromWallpaper(this, prefs) }
            SideEffect {
                WindowBlur.apply(window, prefs.blur)
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = palette.light
                    isAppearanceLightNavigationBars = palette.light
                }
            }
            LauncherTheme(palette) {
                LauncherScreen(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ASK_ABOUT_SCREEN, false) == true) {
            intent.removeExtra(EXTRA_ASK_ABOUT_SCREEN)
            viewModel.onAskAboutScreen()
        }
    }

    companion object {
        /** Set by the accessibility service: open in agent mode with the captured screen attached. */
        const val EXTRA_ASK_ABOUT_SCREEN = "ask_about_screen"
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onStop()
    }
}
