package com.minimal.launcher

import android.app.Application
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minimal.launcher.agent.AgentClient
import com.minimal.launcher.agent.AgentEvent
import com.minimal.launcher.agent.AgentSettings
import com.minimal.launcher.agent.Turn
import com.minimal.launcher.apps.AppEntry
import com.minimal.launcher.apps.AppMatcher
import com.minimal.launcher.apps.AppRepository
import com.minimal.launcher.apps.UsageStore
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.query.TimerParser
import com.minimal.launcher.timer.TimerAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val pending: Boolean = false,
    val error: Boolean = false,
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore(app)
    private val agent = AgentClient()
    val agentSettings = AgentSettings(app)

    val apps: StateFlow<List<AppEntry>> = repository.apps

    var query by mutableStateOf("")
        private set

    /** Bumped on every resume so the UI re-focuses the field and shows the keyboard. */
    var resumeTick by mutableIntStateOf(0)
        private set

    /** Bumped when usage counts change so rankings recompute. */
    var usageVersion by mutableIntStateOf(0)
        private set

    var showSettings by mutableStateOf(false)

    val chat = mutableStateListOf<ChatMessage>()
    var agentBusy by mutableStateOf(false)
        private set

    private var conversationId: String? = null
    private var agentJob: Job? = null

    init {
        repository.start()
    }

    override fun onCleared() {
        repository.stop()
    }

    fun onQueryChange(value: String) {
        query = value
    }

    fun onResume() {
        resumeTick++
    }

    /** Leaving home resets the bar so the next visit starts clean. The chat stays until "?" + Enter. */
    fun onStop() {
        query = ""
    }

    fun onHomePressed() {
        query = ""
    }

    fun onBack() {
        query = ""
    }

    fun search(apps: List<AppEntry>, text: String): List<AppEntry> =
        AppMatcher.rank(text, apps, { it.searchLabel }, { it.searchPackage }, { usage.count(it.key) })

    fun frequent(apps: List<AppEntry>): List<AppEntry> =
        AppMatcher.frequent(apps, { usage.count(it.key) })

    /** Enter on the keyboard. */
    fun submit(topResult: AppEntry?) {
        when (val q = QueryParser.parse(query)) {
            Query.Empty -> Unit
            Query.Settings -> {
                showSettings = true
                query = ""
            }
            is Query.Apps -> topResult?.let(::launch)
            is Query.Timer -> startTimer(q.seconds)
            is Query.Agent -> if (q.prompt.isEmpty()) newConversation() else ask(q.prompt)
        }
    }

    fun launch(entry: AppEntry) {
        try {
            repository.launch(entry)
            usage.increment(entry.key)
            usageVersion++
        } catch (e: Exception) {
            toast(R.string.launch_failed)
            repository.reload()
        }
    }

    fun openAppInfo(entry: AppEntry) {
        runCatching { repository.openAppInfo(entry) }
    }

    private fun startTimer(seconds: Int) {
        val ctx = getApplication<Application>()
        if (TimerAction.start(ctx, seconds)) {
            toast(ctx.getString(R.string.timer_started, TimerParser.describe(seconds)))
            query = ""
        } else {
            toast(R.string.timer_failed)
        }
    }

    private fun newConversation() {
        agentJob?.cancel()
        chat.clear()
        conversationId = null
        toast(R.string.new_conversation)
    }

    private fun ask(prompt: String) {
        val config = agentSettings.config() ?: run {
            toast(R.string.agent_not_configured)
            showSettings = true
            return
        }
        agentJob?.cancel()

        val history = chat.filter { !it.error && !it.pending && it.text.isNotEmpty() }
            .map { Turn(if (it.fromUser) "user" else "assistant", it.text) }
        chat += ChatMessage(fromUser = true, text = prompt)
        chat += ChatMessage(fromUser = false, text = "", pending = true)
        val index = chat.lastIndex
        query = "? "

        agentJob = viewModelScope.launch {
            agentBusy = true
            try {
                agent.send(config, conversationId, history, prompt).collect { event ->
                    when (event) {
                        is AgentEvent.Text -> chat[index] = chat[index].copy(text = chat[index].text + event.chunk)
                        is AgentEvent.Conversation -> conversationId = event.id
                    }
                }
                chat[index] = chat[index].copy(pending = false)
            } catch (e: CancellationException) {
                if (index < chat.size) chat[index] = chat[index].copy(pending = false)
                throw e
            } catch (e: Exception) {
                val ctx = getApplication<Application>()
                chat[index] = chat[index].copy(
                    text = ctx.getString(R.string.agent_error, e.message ?: e.javaClass.simpleName),
                    pending = false,
                    error = true,
                )
            } finally {
                agentBusy = false
            }
        }
    }

    fun saveSettings(endpoint: String, newToken: String?, clearToken: Boolean) {
        agentSettings.endpoint = endpoint
        when {
            clearToken -> agentSettings.token = ""
            !newToken.isNullOrBlank() -> agentSettings.token = newToken
        }
        conversationId = null
        showSettings = false
    }

    private fun toast(@StringRes res: Int) = toast(getApplication<Application>().getString(res))

    private fun toast(text: String) {
        Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()
    }
}
