package com.minimal.launcher

import android.Manifest
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.app.SearchManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minimal.launcher.agent.AgentClient
import com.minimal.launcher.agent.AgentEvent
import com.minimal.launcher.agent.AgentSettings
import com.minimal.launcher.agent.Turn
import com.minimal.launcher.apps.AppRepository
import com.minimal.launcher.apps.UsageStore
import com.minimal.launcher.query.Command
import com.minimal.launcher.query.CommandParser
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.query.TimerParser
import com.minimal.launcher.results.CommandEntry
import com.minimal.launcher.results.ContactEntry
import com.minimal.launcher.results.ContactsSource
import com.minimal.launcher.results.Intents
import com.minimal.launcher.results.PermissionEntry
import com.minimal.launcher.results.ResultItem
import com.minimal.launcher.results.SystemActions
import com.minimal.launcher.results.Torch
import com.minimal.launcher.search.Matcher
import com.minimal.launcher.timer.TimerAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val pending: Boolean = false,
    val error: Boolean = false,
)

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore(app)
    private val contacts = ContactsSource(app)
    private val agent = AgentClient()
    val agentSettings = AgentSettings(app)

    var query by mutableStateOf("")
        private set

    /** Bumped on every resume so the UI re-focuses the field and shows the keyboard. */
    var resumeTick by mutableIntStateOf(0)
        private set

    var showSettings by mutableStateOf(false)

    /** A runtime permission the UI should ask for (set by a [PermissionEntry]). */
    var permissionRequest by mutableStateOf<String?>(null)

    val chat = mutableStateListOf<ChatMessage>()
    var agentBusy by mutableStateOf(false)
        private set

    private var conversationId: String? = null
    private var agentJob: Job? = null

    /** Bumped when usage counts or contact access change, so results recompute. */
    private val refresh = MutableStateFlow(0)

    /** Everything searchable by name: apps, app shortcuts, system actions. */
    private val searchable = combine(repository.apps, repository.shortcuts) { apps, shortcuts ->
        apps + shortcuts + SystemActions.all
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<ResultItem>> =
        combine(snapshotFlow { query }, searchable, refresh) { q, items, _ -> q to items }
            .mapLatest { (q, items) -> computeResults(QueryParser.parse(q), q, items) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        repository.start()
        runCatching { Torch.init(app) }
    }

    override fun onCleared() {
        repository.stop()
    }

    fun onQueryChange(value: String) {
        query = value
    }

    fun onResume() {
        contacts.invalidate()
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

    fun onPermissionResult() {
        contacts.invalidate()
        refresh.value++
    }

    private fun usageOf(item: ResultItem) = usage.count(item.id)

    private suspend fun computeResults(parsed: Query, raw: String, items: List<ResultItem>): List<ResultItem> =
        when (parsed) {
            Query.Empty -> Matcher.frequent(items, ::usageOf)
            is Query.Apps -> Matcher.rank(parsed.text, items, ::usageOf).ifEmpty { listOf(webSearch(parsed.text)) }
            // Command rows first, then anything whose name matches the whole text ("call of duty").
            is Query.Action -> commandResults(parsed.command) + Matcher.rank(raw.trim(), items, ::usageOf, limit = 5)
            else -> emptyList()
        }

    private suspend fun commandResults(command: Command): List<ResultItem> = when (command) {
        is Command.Call -> contactResults(command.target, sms = false)
        is Command.Sms -> contactResults(command.target, sms = true)
        is Command.Navigate -> listOf(
            CommandEntry(str(R.string.cmd_navigate, command.place), intent = {
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(command.place)))
            })
        )
        is Command.WebSearch -> listOf(webSearch(command.text))
        is Command.Alarm -> {
            val time = "%d:%02d".format(command.hour, command.minute)
            listOf(CommandEntry(str(R.string.cmd_alarm, time), intent = {
                Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, command.hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            }))
        }
        is Command.OpenUrl -> {
            val url = if (command.url.startsWith("http://") || command.url.startsWith("https://")) command.url
            else "https://${command.url}"
            listOf(CommandEntry(str(R.string.cmd_url, command.url), intent = { Intent(Intent.ACTION_VIEW, Uri.parse(url)) }))
        }
    }

    private suspend fun contactResults(target: String, sms: Boolean): List<ResultItem> {
        if (CommandParser.isPhoneNumber(target)) {
            val label = str(if (sms) R.string.cmd_sms else R.string.cmd_call, target)
            return listOf(CommandEntry(label, intent = { Intents.callOrSms(target, sms) }))
        }
        if (!contacts.hasPermission()) {
            return listOf(PermissionEntry(str(R.string.contacts_permission), Manifest.permission.READ_CONTACTS))
        }
        val entries = withContext(Dispatchers.IO) { contacts.load() }.map { ContactEntry(it, sms) }
        // "התקשר לדני" → try both "לדני" and "דני".
        val variants = listOf(target, CommandParser.stripHebrewPrefix(target, 'ל')).distinct()
        return variants.flatMap { Matcher.rank(it, entries, ::usageOf, limit = 6) }.distinctBy { it.id }.take(6)
    }

    private fun webSearch(text: String) = CommandEntry(
        label = str(R.string.cmd_search, text),
        intent = { Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text) },
        fallback = { Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(text))) },
    )

    /** Enter on the keyboard. */
    fun submit() {
        when (val q = QueryParser.parse(query)) {
            Query.Empty -> Unit
            Query.Settings -> {
                showSettings = true
                query = ""
            }
            is Query.Timer -> startTimer(q.seconds)
            is Query.Agent -> if (q.prompt.isEmpty()) newConversation() else ask(q.prompt)
            is Query.Apps, is Query.Action -> results.value.firstOrNull()?.let(::open)
        }
    }

    fun open(item: ResultItem) {
        if (item is PermissionEntry) {
            permissionRequest = item.permission
            return
        }
        try {
            item.open(getApplication())
            if (item.tracksUsage) {
                usage.increment(item.id)
                refresh.value++
            }
            query = ""
        } catch (e: Exception) {
            toast(R.string.launch_failed)
            repository.reload()
        }
    }

    fun openInfo(item: ResultItem) {
        runCatching { item.openInfo(getApplication()) }
    }

    private fun startTimer(seconds: Int) {
        if (TimerAction.start(getApplication(), seconds)) {
            toast(str(R.string.timer_started, TimerParser.describe(seconds)))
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
                chat[index] = chat[index].copy(
                    text = str(R.string.agent_error, e.message ?: e.javaClass.simpleName),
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

    private fun str(@StringRes res: Int, vararg args: Any): String = getApplication<Application>().getString(res, *args)

    private fun toast(@StringRes res: Int) = toast(str(res))

    private fun toast(text: String) {
        Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()
    }
}
