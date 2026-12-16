package com.minimal.launcher.apps

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** An item fixed on the home screen. The label is kept so settings can show it without loading apps. */
data class Pin(val id: String, val label: String)

data class Custom(
    val aliases: Map<String, String> = emptyMap(),
    val hidden: Set<String> = emptySet(),
    /** Home screen items, top to bottom. */
    val pins: List<Pin> = emptyList(),
    /** Never fill the home screen with these, however often they're used (still searchable). */
    val noFrequent: Set<String> = emptySet(),
)

/**
 * User aliases ("wa" → WhatsApp), hidden items and home-screen pins, keyed by result id.
 * One shared instance so the launcher sees changes made in the settings screen right away.
 */
object Customizations {
    private var aliasPrefs: SharedPreferences? = null
    private var hiddenPrefs: SharedPreferences? = null
    private var pinPrefs: SharedPreferences? = null
    private var noFrequentPrefs: SharedPreferences? = null

    private val _state = MutableStateFlow(Custom())
    val state: StateFlow<Custom> = _state.asStateFlow()

    fun init(context: Context) {
        if (aliasPrefs != null) return
        val app = context.applicationContext
        aliasPrefs = app.getSharedPreferences("aliases", Context.MODE_PRIVATE)
        hiddenPrefs = app.getSharedPreferences("hidden", Context.MODE_PRIVATE)
        pinPrefs = app.getSharedPreferences("pins", Context.MODE_PRIVATE)
        noFrequentPrefs = app.getSharedPreferences("no_frequent", Context.MODE_PRIVATE)
        _state.value = load()
    }

    private fun load() = Custom(
        aliases = aliasPrefs?.all.orEmpty().mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap(),
        hidden = hiddenPrefs?.all.orEmpty().keys.toSet(),
        pins = runCatching {
            val array = JSONArray(pinPrefs?.getString("list", "[]") ?: "[]")
            (0 until array.length()).map { i ->
                array.getJSONObject(i).let { Pin(it.getString("id"), it.optString("label")) }
            }
        }.getOrDefault(emptyList()),
        noFrequent = noFrequentPrefs?.all.orEmpty().keys.toSet(),
    )

    /** Keep [id] out of (or let it back into) the automatic "most used" part of the home screen. */
    fun setNoFrequent(id: String, excluded: Boolean) {
        noFrequentPrefs?.edit()?.apply { if (excluded) putBoolean(id, true) else remove(id) }?.apply()
        _state.value = load()
    }

    fun setAlias(id: String, alias: String?) {
        val value = alias?.trim().orEmpty()
        aliasPrefs?.edit()?.apply { if (value.isEmpty()) remove(id) else putString(id, value) }?.apply()
        _state.value = load()
    }

    fun setHidden(id: String, hidden: Boolean) {
        hiddenPrefs?.edit()?.apply { if (hidden) putBoolean(id, true) else remove(id) }?.apply()
        _state.value = load()
    }

    fun isPinned(id: String) = _state.value.pins.any { it.id == id }

    fun pin(id: String, label: String) {
        if (isPinned(id)) return
        savePins(_state.value.pins + Pin(id, label))
    }

    fun unpin(id: String) = savePins(_state.value.pins.filterNot { it.id == id })

    /** Moves a pin [delta] places (-1 = up, +1 = down). */
    fun move(id: String, delta: Int) {
        val pins = _state.value.pins.toMutableList()
        val from = pins.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in pins.indices) return
        pins.add(to, pins.removeAt(from))
        savePins(pins)
    }

    private fun savePins(pins: List<Pin>) {
        val array = JSONArray()
        pins.forEach { array.put(JSONObject().put("id", it.id).put("label", it.label)) }
        pinPrefs?.edit()?.putString("list", array.toString())?.apply()
        _state.value = load()
    }
}
