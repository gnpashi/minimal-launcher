package com.minimal.launcher.agent

import com.minimal.launcher.query.TimerParser
import org.json.JSONException
import org.json.JSONObject

/** Something the agent asks the launcher to do on the phone. */
sealed interface AgentAction {
    data class OpenApp(val name: String) : AgentAction
    data class Timer(val seconds: Int, val label: String?) : AgentAction
    data class Alarm(val hour: Int, val minute: Int, val label: String?) : AgentAction
    data class Call(val target: String) : AgentAction
    data class Sms(val target: String, val text: String?) : AgentAction
    data class WhatsApp(val target: String, val text: String?) : AgentAction
    data class Navigate(val place: String) : AgentAction
    data class OpenUrl(val url: String) : AgentAction
    data class Search(val query: String) : AgentAction
    /** Needs the accessibility service: lock_screen, notifications, quick_settings, recents, power_menu, previous_app. */
    data class System(val name: String) : AgentAction
}

/**
 * Reads actions out of an agent response (a whole JSON body or one SSE `data:` chunk):
 *
 *   {"reply": "בסדר", "actions": [{"type": "timer", "minutes": 20, "label": "לצאת"}]}
 *   {"action": {"type": "open_app", "app": "WhatsApp"}}
 *   {"action": "call", "contact": "אמא"}
 */
object AgentActions {
    /** Advertised to the agent in every request. */
    val systemTypes = listOf("lock_screen", "notifications", "quick_settings", "recents", "power_menu", "previous_app")

    val supported = listOf("open_app", "timer", "alarm", "call", "sms", "whatsapp", "navigate", "open_url", "search") + systemTypes

    private val time = Regex("""^(\d{1,2}):(\d{2})$""")

    fun extract(payload: String): List<AgentAction> {
        val trimmed = payload.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        val obj = try {
            JSONObject(trimmed)
        } catch (e: JSONException) {
            return emptyList()
        }
        val found = mutableListOf<AgentAction>()
        when (val action = obj.opt("action")) {
            is JSONObject -> parse(action)?.let(found::add)
            is String -> parse(obj, action)?.let(found::add)
        }
        obj.optJSONArray("actions")?.let { list ->
            for (i in 0 until list.length()) list.optJSONObject(i)?.let(::parse)?.let(found::add)
        }
        return found
    }

    fun parse(obj: JSONObject, typeOverride: String? = null): AgentAction? {
        val type = (typeOverride ?: obj.optString("type").ifEmpty { obj.optString("name") }).lowercase()
        fun str(vararg keys: String): String? =
            keys.firstNotNullOfOrNull { key -> obj.optString(key).takeIf { it.isNotBlank() && !obj.isNull(key) } }

        return when (type) {
            "open_app", "open", "launch" -> str("app", "target", "query", "label")?.let(AgentAction::OpenApp)
            "timer" -> {
                val seconds = obj.optInt("seconds") + obj.optInt("minutes") * 60 + obj.optInt("hours") * 3600
                val total = if (seconds > 0) seconds else str("duration")?.let(TimerParser::parse) ?: 0
                if (total in 1..TimerParser.MAX_SECONDS) AgentAction.Timer(total, str("label", "message")) else null
            }
            "alarm" -> {
                val fromTime = str("time")?.let { time.matchEntire(it) }
                val hour = fromTime?.groupValues?.get(1)?.toInt() ?: obj.optInt("hour", -1)
                val minute = fromTime?.groupValues?.get(2)?.toInt() ?: obj.optInt("minute", obj.optInt("minutes", 0))
                if (hour in 0..23 && minute in 0..59) AgentAction.Alarm(hour, minute, str("label", "message")) else null
            }
            "call", "dial" -> str("number", "contact", "target", "to")?.let(AgentAction::Call)
            "sms", "text_message" -> str("number", "contact", "target", "to")
                ?.let { AgentAction.Sms(it, str("text", "body", "message")) }
            "whatsapp", "wa" -> str("number", "contact", "target", "to")
                ?.let { AgentAction.WhatsApp(it, str("text", "body", "message")) }
            "navigate", "nav", "directions" -> str("place", "destination", "address", "query")?.let(AgentAction::Navigate)
            "open_url", "url", "open_link" -> str("url", "link")?.let(AgentAction::OpenUrl)
            "search", "web_search" -> str("query", "q", "text")?.let(AgentAction::Search)
            "lock" -> AgentAction.System("lock_screen")
            in systemTypes -> AgentAction.System(type)
            else -> null
        }
    }
}
