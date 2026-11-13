package com.minimal.launcher.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import com.minimal.launcher.R

/** Global actions through [LauncherAccessibilityService]. */
object SystemControl {
    /** Name (also the agent action type) → how to run it. */
    private val actions: Map<String, (AccessibilityService) -> Boolean> = buildMap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            put("lock_screen") { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }
        }
        put("notifications") { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) }
        put("quick_settings") { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) }
        put("recents") { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) }
        put("power_menu") { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG) }
        // Recents twice jumps back to the last app on most devices.
        put("previous_app") { service ->
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS).also {
                Handler(Looper.getMainLooper()).postDelayed(
                    { service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) }, 350
                )
            }
        }
    }

    val names: Set<String> get() = actions.keys

    fun isEnabled(): Boolean = LauncherAccessibilityService.instance != null

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Runs [name]. Returns false if the service is off or the action failed. */
    fun perform(name: String): Boolean {
        val service = LauncherAccessibilityService.instance ?: return false
        return actions[name]?.invoke(service) ?: false
    }

    /** For taps and gestures: if the service is off, explain and open the settings screen. */
    fun performOrSetup(context: Context, name: String) {
        if (isEnabled()) {
            perform(name)
        } else {
            Toast.makeText(context, R.string.a11y_needed, Toast.LENGTH_LONG).show()
            context.startActivity(settingsIntent())
        }
    }
}
