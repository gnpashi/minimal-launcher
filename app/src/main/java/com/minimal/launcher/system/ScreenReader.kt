package com.minimal.launcher.system

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

data class ScreenCapture(val packageName: String, val appLabel: String, val text: String)

/** Hands a capture from the accessibility service to the launcher, once. */
object ScreenContext {
    @Volatile
    var pending: ScreenCapture? = null

    fun take(): ScreenCapture? = pending.also { pending = null }
}

/** Visible text of the app on screen. Password fields are skipped. */
object ScreenReader {
    private const val MAX_CHARS = 8000
    private const val MAX_NODES = 3000

    fun capture(service: AccessibilityService): ScreenCapture? {
        // The active window may be our own invisible assist activity; then take the topmost app window.
        val candidates = sequenceOf(service.rootInActiveWindow) + service.windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .map { it.root }
        val root = candidates.filterNotNull()
            .firstOrNull { it.packageName != null && it.packageName.toString() != service.packageName }
            ?: return null
        val pkg = root.packageName.toString()

        val lines = LinkedHashSet<String>()
        var nodes = 0
        var chars = 0
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || nodes++ > MAX_NODES || chars > MAX_CHARS) return
            if (node.isPassword) return
            val text = (node.text ?: node.contentDescription)?.toString()?.trim()
            if (!text.isNullOrEmpty() && lines.add(text)) chars += text.length + 1
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        if (lines.isEmpty()) return null

        val pm = service.packageManager
        val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        return ScreenCapture(pkg, label, lines.joinToString("\n").take(MAX_CHARS))
    }
}
