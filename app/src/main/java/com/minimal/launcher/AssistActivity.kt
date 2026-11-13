package com.minimal.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.minimal.launcher.system.LauncherAccessibilityService
import com.minimal.launcher.system.ScreenContext
import com.minimal.launcher.system.ScreenReader

/**
 * Entry point when Minimal is the default digital assistant (corner swipe / long-press power).
 * Invisible: while it is on top the previous app is still on screen, so the accessibility
 * service (if enabled) can read it; then the launcher opens in agent mode.
 */
class AssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScreenContext.pending = LauncherAccessibilityService.instance?.let { ScreenReader.capture(it) }
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.EXTRA_ASK_ABOUT_SCREEN, true)
        )
        finish()
        overridePendingTransition(0, 0)
    }
}
