package com.minimal.launcher.results

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.minimal.launcher.search.SearchKey
import com.minimal.launcher.search.Searchable

/** Small tappable icon at the end of a row (call / WhatsApp / SMS on a contact). */
class QuickAction(val glyph: Glyph, val permission: String? = null, val run: (Context) -> Unit)

/** A row in the result list. Enter opens the first one. */
interface ResultItem : Searchable {
    val subtitle: String? get() = null

    /** Line icon before the label (commands, contacts); apps have none. */
    val glyph: Glyph? get() = null

    /** Whether opening it counts toward "frequently used". */
    val tracksUsage: Boolean get() = true

    /** Can get an alias / be hidden (long press menu). */
    val customizable: Boolean get() = false

    /** Has an "app info" screen. */
    val hasInfo: Boolean get() = false

    val quickActions: List<QuickAction> get() = emptyList()

    /** Runtime permission to ask for (once) before opening, e.g. CALL_PHONE for direct calls. */
    val permission: String? get() = null

    /** Throws if it can't be opened. */
    fun open(context: Context)

    /** Long press. */
    fun openInfo(context: Context) {}
}

/** One-off row produced by a typed command ("call 052…", "g weather", …). */
class CommandEntry(
    override val label: String,
    override val subtitle: String? = null,
    override val glyph: Glyph? = null,
    override val permission: String? = null,
    private val intent: () -> Intent,
    private val fallback: (() -> Intent)? = null,
) : ResultItem {
    override val id = "cmd:$label"
    override val keys = emptyList<SearchKey>()
    override val tracksUsage = false

    override fun open(context: Context) {
        try {
            context.startActivity(intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            val fb = fallback ?: throw e
            context.startActivity(fb().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Row that asks for a runtime permission instead of opening something. */
class PermissionEntry(override val label: String, val requested: String) : ResultItem {
    override val glyph = Glyph.CONTACTS
    override val id = "perm:$requested"
    override val keys = emptyList<SearchKey>()
    override val tracksUsage = false
    override fun open(context: Context) = Unit
}
