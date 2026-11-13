package com.minimal.launcher.ui

import android.os.Build
import android.view.Window
import android.view.WindowManager

/** Blurs whatever is behind the window (wallpaper or the app under the overlay). Android 12+. */
object WindowBlur {
    fun apply(window: Window, enabled: Boolean, radiusDp: Int = 28) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val on = enabled && window.windowManager.isCrossWindowBlurEnabled
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = (radiusDp * window.context.resources.displayMetrics.density).toInt()
            }
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }
}
