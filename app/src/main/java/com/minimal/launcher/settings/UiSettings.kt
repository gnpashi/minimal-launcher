package com.minimal.launcher.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Look & behavior switches from the settings screen. */
data class UiPrefs(
    /** Blur the app behind the assist overlay (Android 12+). */
    val blur: Boolean = true,
    /** Darkening over the wallpaper, 0..0.8. */
    val dim: Float = 0.45f,
    /** Accent color from the wallpaper (Android 12+). */
    val wallpaperAccent: Boolean = true,
    /** Dark text when the wallpaper is light (Android 12+). */
    val adaptiveText: Boolean = true,
    val animations: Boolean = true,
    val haptics: Boolean = true,
    /** Notification count instead of a dot. */
    val badgeCount: Boolean = false,
    /** "Enable notification access / accessibility" rows on the home list. */
    val setupRowsOnHome: Boolean = false,
    val autoKeyboard: Boolean = true,
    val showClock: Boolean = true,
    val swipeDownNotifications: Boolean = true,
    val doubleTapLock: Boolean = true,
    /** "rubik", "heebo" or "assistant". */
    val font: String = "rubik",
    /** Fill the home screen with the most used items after the pinned ones. */
    val fillWithFrequent: Boolean = true,
    /** How many items the home screen shows (pinned + most used), not counting notifications. */
    val homeSlots: Int = 8,
)

object UiSettings {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(UiPrefs())
    val state: StateFlow<UiPrefs> = _state.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("ui", Context.MODE_PRIVATE)
        prefs = p
        val d = UiPrefs()
        _state.value = UiPrefs(
            blur = p.getBoolean("blur", d.blur),
            dim = p.getFloat("dim", d.dim),
            wallpaperAccent = p.getBoolean("wallpaperAccent", d.wallpaperAccent),
            adaptiveText = p.getBoolean("adaptiveText", d.adaptiveText),
            animations = p.getBoolean("animations", d.animations),
            haptics = p.getBoolean("haptics", d.haptics),
            badgeCount = p.getBoolean("badgeCount", d.badgeCount),
            setupRowsOnHome = p.getBoolean("setupRowsOnHome", d.setupRowsOnHome),
            autoKeyboard = p.getBoolean("autoKeyboard", d.autoKeyboard),
            showClock = p.getBoolean("showClock", d.showClock),
            swipeDownNotifications = p.getBoolean("swipeDownNotifications", d.swipeDownNotifications),
            doubleTapLock = p.getBoolean("doubleTapLock", d.doubleTapLock),
            font = p.getString("font", d.font) ?: d.font,
            fillWithFrequent = p.getBoolean("fillWithFrequent", d.fillWithFrequent),
            homeSlots = p.getInt("homeSlots", d.homeSlots),
        )
    }

    fun update(transform: (UiPrefs) -> UiPrefs) {
        val next = transform(_state.value)
        _state.value = next
        prefs?.edit()?.apply {
            putBoolean("blur", next.blur)
            putFloat("dim", next.dim)
            putBoolean("wallpaperAccent", next.wallpaperAccent)
            putBoolean("adaptiveText", next.adaptiveText)
            putBoolean("animations", next.animations)
            putBoolean("haptics", next.haptics)
            putBoolean("badgeCount", next.badgeCount)
            putBoolean("setupRowsOnHome", next.setupRowsOnHome)
            putBoolean("autoKeyboard", next.autoKeyboard)
            putBoolean("showClock", next.showClock)
            putBoolean("swipeDownNotifications", next.swipeDownNotifications)
            putBoolean("doubleTapLock", next.doubleTapLock)
            putString("font", next.font)
            putBoolean("fillWithFrequent", next.fillWithFrequent)
            putInt("homeSlots", next.homeSlots)
        }?.apply()
    }
}
