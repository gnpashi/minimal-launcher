package com.minimal.launcher.apps

import android.content.Context

/** How many times each app was opened from the launcher. */
class UsageStore(context: Context) {
    private val prefs = context.getSharedPreferences("usage", Context.MODE_PRIVATE)
    private var cache: Map<String, Int> = load()

    private fun load(): Map<String, Int> =
        prefs.all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap()

    fun count(key: String): Int = cache[key] ?: 0

    fun increment(key: String) {
        val next = count(key) + 1
        prefs.edit().putInt(key, next).apply()
        cache = cache + (key to next)
    }
}
