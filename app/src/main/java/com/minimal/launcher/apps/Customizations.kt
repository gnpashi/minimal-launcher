package com.minimal.launcher.apps

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Custom(val aliases: Map<String, String> = emptyMap(), val hidden: Set<String> = emptySet())

/** User aliases ("wa" → WhatsApp) and hidden items, keyed by result id. */
class Customizations(context: Context) {
    private val aliasPrefs = context.getSharedPreferences("aliases", Context.MODE_PRIVATE)
    private val hiddenPrefs = context.getSharedPreferences("hidden", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<Custom> = _state.asStateFlow()

    private fun load() = Custom(
        aliases = aliasPrefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap(),
        hidden = hiddenPrefs.all.keys.toSet(),
    )

    fun setAlias(id: String, alias: String?) {
        val value = alias?.trim().orEmpty()
        aliasPrefs.edit().apply { if (value.isEmpty()) remove(id) else putString(id, value) }.apply()
        _state.value = load()
    }

    fun setHidden(id: String, hidden: Boolean) {
        hiddenPrefs.edit().apply { if (hidden) putBoolean(id, true) else remove(id) }.apply()
        _state.value = load()
    }
}
