package com.minimal.launcher.agent

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Pulls text out of whatever the agent sends back, so the launcher works with
 * most agent APIs without a custom adapter:
 *  - plain text
 *  - JSON like {"reply": "..."}, {"text": "..."}, {"response": "..."}, {"output": "..."} …
 *  - streaming chunks like {"delta": "..."}, {"delta": {"text": "..."}},
 *    {"choices": [{"delta": {"content": "..."}}]}
 */
object AgentResponseParser {
    private val textKeys = listOf(
        "text", "delta", "content", "reply", "response", "answer", "output", "message", "completion", "result",
    )
    private val conversationKeys = listOf("conversation_id", "conversationId", "session_id", "sessionId", "thread_id")

    /** Text in [payload], or null if it is JSON that carries no text (metadata, pings). */
    fun extractText(payload: String): String? {
        val trimmed = payload.trim()
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[") && !trimmed.startsWith("\"")) return payload
        return try {
            fromValue(JSONTokener(trimmed).nextValue())
        } catch (e: JSONException) {
            payload
        }
    }

    fun extractConversationId(payload: String): String? {
        val trimmed = payload.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val obj = JSONObject(trimmed)
            conversationKeys.firstNotNullOfOrNull { key -> obj.optString(key).takeIf { it.isNotBlank() } }
        } catch (e: JSONException) {
            null
        }
    }

    private fun fromValue(value: Any?): String? = when (value) {
        is String -> value
        is JSONObject -> fromObject(value)
        is JSONArray -> (0 until value.length())
            .mapNotNull { fromValue(value.get(it)) }
            .joinToString("")
            .ifEmpty { null }
        else -> null
    }

    private fun fromObject(obj: JSONObject): String? {
        for (key in textKeys) {
            if (obj.has(key) && !obj.isNull(key)) fromValue(obj.get(key))?.let { return it }
        }
        obj.optJSONArray("choices")?.let { choices ->
            if (choices.length() > 0) fromValue(choices.get(0))?.let { return it }
        }
        return null
    }
}
