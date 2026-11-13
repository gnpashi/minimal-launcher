package com.minimal.launcher.system

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.minimal.launcher.MainActivity
import com.minimal.launcher.R

/**
 * System actions (lock, notifications, quick settings, recents…) and, only when the
 * accessibility button is pressed inside another app, a one-off read of that screen for the agent.
 * It reacts to no events and keeps nothing.
 */
class LauncherAccessibilityService : AccessibilityService() {
    private val buttonCallback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) = askAboutScreen()
    }

    override fun onServiceConnected() {
        instance = this
        accessibilityButtonController.registerAccessibilityButtonCallback(buttonCallback)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        runCatching { accessibilityButtonController.unregisterAccessibilityButtonCallback(buttonCallback) }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** Reads the current screen and opens the launcher in agent mode with it attached. */
    private fun askAboutScreen() {
        val capture = ScreenReader.capture(this)
        if (capture == null) {
            Toast.makeText(this, R.string.no_screen, Toast.LENGTH_SHORT).show()
            return
        }
        ScreenContext.pending = capture
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.EXTRA_ASK_ABOUT_SCREEN, true)
        )
    }

    companion object {
        @Volatile
        var instance: LauncherAccessibilityService? = null
            private set
    }
}
