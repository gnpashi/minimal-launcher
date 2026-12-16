package com.minimal.launcher.results

import android.content.Context
import com.minimal.launcher.query.Command
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.search.SearchKey

/**
 * A command you ran before ("נווט לעבודה", "wa אמא", "5m"), kept so it can show among the most used,
 * be pinned, get an alias, and be found by search. Opening it runs the text again (the launcher
 * handles that; [open] itself does nothing).
 */
class QueryItem(val text: String, override val label: String) : ResultItem {
    override val id = idFor(text)
    override val glyph = glyphFor(text)
    override val keys = listOf(SearchKey(label), SearchKey(text))
    override val customizable = true

    override fun open(context: Context) = Unit

    companion object {
        private const val PREFIX = "q:"

        fun idFor(text: String) = PREFIX + text.trim().lowercase()

        fun isQueryId(id: String) = id.startsWith(PREFIX)

        fun textOf(id: String) = id.removePrefix(PREFIX)

        fun glyphFor(text: String): Glyph? = when (val q = QueryParser.parse(text)) {
            is Query.Timer -> Glyph.TIMER
            is Query.Action -> when (q.command) {
                is Command.Call -> Glyph.CALL
                is Command.Sms -> Glyph.SMS
                is Command.WhatsApp -> Glyph.CHAT
                is Command.Navigate -> Glyph.NAVIGATE
                is Command.WebSearch -> Glyph.SEARCH
                is Command.Alarm -> Glyph.ALARM
                is Command.OpenUrl -> Glyph.LINK
            }
            else -> null
        }
    }
}
