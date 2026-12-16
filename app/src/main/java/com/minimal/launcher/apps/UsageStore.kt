package com.minimal.launcher.apps

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How many times each item was opened from the launcher, plus its label so the settings screen can
 * list "most used" items without loading apps or contacts. One shared instance.
 */
object UsageStore {
    private var counts: SharedPreferences? = null
    private var labels: SharedPreferences? = null

    private val _state = MutableStateFlow<Map<String, Int>>(emptyMap())
    val state: StateFlow<Map<String, Int>> = _state.asStateFlow()

    fun init(context: Context) {
        if (counts != null) return
        val app = context.applicationContext
        counts = app.getSharedPreferences("usage", Context.MODE_PRIVATE)
        labels = app.getSharedPreferences("usage_labels", Context.MODE_PRIVATE)
        _state.value = load()
    }

    private fun load(): Map<String, Int> =
        counts?.all.orEmpty().mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap()

    fun count(id: String): Int = _state.value[id] ?: 0

    fun label(id: String): String? = labels?.getString(id, null)

    fun increment(id: String, label: String) {
        val next = count(id) + 1
        counts?.edit()?.putInt(id, next)?.apply()
        labels?.edit()?.putString(id, label)?.apply()
        _state.value = _state.value + (id to next)
    }

    /** Forget how often [id] was used. */
    fun reset(id: String) {
        counts?.edit()?.remove(id)?.apply()
        _state.value = _state.value - id
    }
}
