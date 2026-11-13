package com.minimal.launcher.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import com.minimal.launcher.system.ScreenCapture
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AgentConfig(val endpoint: String, val token: String)

data class Turn(val role: String, val content: String)

sealed interface AgentEvent {
    data class Text(val chunk: String) : AgentEvent
    data class Conversation(val id: String) : AgentEvent
    data class Action(val action: AgentAction) : AgentEvent
}

class AgentException(message: String) : IOException(message)

/**
 * Talks to the user's own cloud agent over HTTP.
 *
 * Request:  POST <endpoint>
 *           Authorization: Bearer <token>          (if a token is set)
 *           {"message": "...", "conversation_id": "...", "messages": [{"role","content"}…],
 *            "client": {"name", "platform", "locale", "time", "timezone", "actions": [...]},
 *            "screen": {"app", "package", "text"}}     (only when a screen was attached)
 * Response: text/event-stream (data: lines), JSON, or plain text. See [AgentResponseParser].
 *           Phone actions ride along as "action"/"actions" fields. See [AgentActions].
 *           A conversation id may come back in an X-Conversation-Id header or a
 *           "conversation_id"/"session_id" JSON field; it is sent with the next message.
 */
class AgentClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build(),
) {
    fun send(
        config: AgentConfig,
        conversationId: String?,
        history: List<Turn>,
        message: String,
        screen: ScreenCapture? = null,
    ): Flow<AgentEvent> = flow {
        val payload = JSONObject().apply {
            put("message", message)
            if (conversationId != null) put("conversation_id", conversationId)
            put("messages", JSONArray().apply {
                (history + Turn("user", message)).forEach {
                    put(JSONObject().put("role", it.role).put("content", it.content))
                }
            })
            if (screen != null) {
                put("screen", JSONObject().put("app", screen.appLabel).put("package", screen.packageName).put("text", screen.text))
            }
            put("client", JSONObject().apply {
                put("name", "minimal-launcher")
                put("platform", "android")
                put("locale", Locale.getDefault().toLanguageTag())
                put("time", ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                put("timezone", ZoneId.systemDefault().id)
                put("actions", JSONArray(AgentActions.supported))
            })
        }
        val request = Request.Builder()
            .url(config.endpoint)
            .post(payload.toString().toRequestBody(JSON))
            .header("Accept", "text/event-stream, application/json, text/plain")
            .apply { if (config.token.isNotBlank()) header("Authorization", "Bearer ${config.token}") }
            .build()

        val call = http.newCall(request)
        currentCoroutineContext().job.invokeOnCompletion { call.cancel() }

        call.execute().use { response ->
            val body = response.body ?: throw AgentException("empty response")
            if (!response.isSuccessful) {
                throw AgentException("HTTP ${response.code} ${body.string().take(300)}".trim())
            }
            response.header("X-Conversation-Id")?.let { emit(AgentEvent.Conversation(it)) }

            val contentType = response.header("Content-Type").orEmpty()
            if (contentType.contains("event-stream")) {
                val source = body.source()
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").removePrefix(" ")
                    if (data.trim() == "[DONE]") break
                    AgentResponseParser.extractConversationId(data)?.let { emit(AgentEvent.Conversation(it)) }
                    AgentResponseParser.extractText(data)?.takeIf { it.isNotEmpty() }?.let { emit(AgentEvent.Text(it)) }
                    AgentActions.extract(data).forEach { emit(AgentEvent.Action(it)) }
                }
            } else {
                val text = body.string()
                AgentResponseParser.extractConversationId(text)?.let { emit(AgentEvent.Conversation(it)) }
                val actions = AgentActions.extract(text)
                val reply = AgentResponseParser.extractText(text) ?: text.takeIf { actions.isEmpty() }
                reply?.let { emit(AgentEvent.Text(it)) }
                actions.forEach { emit(AgentEvent.Action(it)) }
            }
        }
    }.flowOn(Dispatchers.IO)

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
