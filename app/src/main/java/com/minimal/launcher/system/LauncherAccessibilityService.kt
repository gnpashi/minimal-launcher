package com.minimal.launcher.system

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.minimal.launcher.MainActivity
import com.minimal.launcher.R
import kotlin.math.hypot

/**
 * System actions (lock, notifications, quick settings, recents…) and, only when the
 * accessibility button is pressed inside another app, a one-off read of that screen for the agent.
 * It reacts to no events and keeps nothing.
 */
class LauncherAccessibilityService : AccessibilityService() {
    private val buttonCallback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) = askAboutScreen()
    }

    private var cornerZone: View? = null

    override fun onServiceConnected() {
        instance = this
        accessibilityButtonController.registerAccessibilityButtonCallback(buttonCallback)
        addCornerZone()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        runCatching { accessibilityButtonController.unregisterAccessibilityButtonCallback(buttonCallback) }
        removeCornerZone()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        removeCornerZone()
        super.onDestroy()
    }

    /**
     * Invisible touch zone in the bottom-right corner, just above the navigation gesture area.
     * Swiping from it into the screen (up and/or left) asks the agent about the current screen.
     */
    private fun addCornerZone() {
        if (cornerZone != null) return
        val density = resources.displayMetrics.density
        val size = (CORNER_DP * density).toInt()
        val view = View(this)
        view.setOnTouchListener(CornerSwipe(SWIPE_DP * density) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            askAboutScreen()
        })
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.RIGHT
            y = navigationBarHeight()
        }
        runCatching {
            getSystemService(WindowManager::class.java).addView(view, params)
            cornerZone = view
        }
    }

    private fun removeCornerZone() {
        cornerZone?.let { view -> runCatching { getSystemService(WindowManager::class.java).removeView(view) } }
        cornerZone = null
    }

    private fun navigationBarHeight(): Int {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    /** Fires once per touch when the finger travels [threshold] px up/left from where it went down. */
    private class CornerSwipe(private val threshold: Float, private val onSwipe: () -> Unit) : View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var fired = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    fired = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    if (!fired && dx <= 0 && dy <= 0 && hypot(dx, dy) >= threshold) {
                        fired = true
                        onSwipe()
                    }
                }
            }
            return true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** Reads the current screen and opens the launcher in agent mode with it attached. */
    private fun askAboutScreen() {
        // Already in the launcher: nothing to attach.
        if (rootInActiveWindow?.packageName == packageName) return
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
        private const val CORNER_DP = 32
        private const val SWIPE_DP = 48

        @Volatile
        var instance: LauncherAccessibilityService? = null
            private set
    }
}
