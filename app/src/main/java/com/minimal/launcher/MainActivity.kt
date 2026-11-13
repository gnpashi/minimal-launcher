package com.minimal.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.minimal.launcher.ui.LauncherScreen
import com.minimal.launcher.ui.LauncherTheme

class MainActivity : ComponentActivity() {
    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A launcher never "goes back" anywhere; back only clears the bar.
        onBackPressedDispatcher.addCallback(this) { viewModel.onBack() }
        handleIntent(intent)
        setContent {
            LauncherTheme {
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
