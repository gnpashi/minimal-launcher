package com.minimal.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.minimal.launcher.apps.Customizations
import com.minimal.launcher.apps.UsageStore
import com.minimal.launcher.settings.UiSettings
import com.minimal.launcher.ui.LauncherTheme
import com.minimal.launcher.ui.SettingsScreen

/** Minimal's own settings: look, motion, home screen, permissions. */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        UiSettings.init(this)
        Customizations.init(this)
        UsageStore.init(this)
        setContent {
            LauncherTheme {
                SettingsScreen()
            }
        }
    }
}
