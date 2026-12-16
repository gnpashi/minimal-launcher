package com.minimal.launcher

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minimal.launcher.apps.AppEntry
import com.minimal.launcher.apps.AppRepository
import com.minimal.launcher.apps.Custom
import com.minimal.launcher.apps.Customizations
import com.minimal.launcher.apps.UsageStore
import com.minimal.launcher.notifications.AppNotifications
import com.minimal.launcher.notifications.NotificationWatcher
import com.minimal.launcher.query.Command
import com.minimal.launcher.query.CommandParser
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.query.TimerParser
import com.minimal.launcher.results.CommandEntry
import com.minimal.launcher.results.ContactEntry
import com.minimal.launcher.results.ContactMode
import com.minimal.launcher.results.ContactRecord
import com.minimal.launcher.results.ContactsSource
import com.minimal.launcher.results.Glyph
import com.minimal.launcher.results.Intents
import com.minimal.launcher.results.PermissionEntry
import com.minimal.launcher.results.PersonEntry
import com.minimal.launcher.results.QueryItem
import com.minimal.launcher.results.QuickAction
import com.minimal.launcher.results.ResultItem
import com.minimal.launcher.results.SystemActions
import com.minimal.launcher.results.Torch
import com.minimal.launcher.results.WhatsApp
import com.minimal.launcher.search.Completion
import com.minimal.launcher.search.Matcher
import com.minimal.launcher.search.SearchKey
import com.minimal.launcher.settings.UiSettings
import com.minimal.launcher.timer.TimerAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = AppRepository(app, viewModelScope)
    private val usage = UsageStore.apply { init(app) }
    private val contacts = ContactsSource(app)
    private val custom = Customizations.apply { init(app) }

    /** What to do once the permission the UI is asking for has been answered. */
    private var afterPermission: (() -> Unit)? = null

    var query by mutableStateOf("")
        private set

    /** Bumped on every resume so the UI re-focuses the field and shows the keyboard. */
    var resumeTick by mutableIntStateOf(0)
        private set

    /** Bumped after something ran (app opened, timer set) for a light haptic tick. */
    var hapticTick by mutableIntStateOf(0)
        private set

    /** Item whose long-press menu (alias / hide / info) is open. */
    var optionsFor by mutableStateOf<ResultItem?>(null)
        private set

    /** A runtime permission the UI should ask for (set by a [PermissionEntry]). */
    var permissionRequest by mutableStateOf<String?>(null)

    /** Bumped when usage counts or contact access change, so results recompute. */
    private val refresh = MutableStateFlow(0)

    /** Everything searchable by name: apps, app shortcuts, system actions. */
    private val searchable: StateFlow<List<ResultItem>> =
        combine(repository.apps, repository.shortcuts) { apps, shortcuts -> apps + shortcuts + SystemActions.all }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SystemActions.all)

    /** Active notification counts per app (empty until notification access is granted). */
    val notifications: StateFlow<Map<String, AppNotifications>> = NotificationWatcher.state

    private data class Inputs(
        val query: String,
        val items: List<ResultItem>,
        val custom: Custom,
        val notifications: Map<String, AppNotifications>,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<ResultItem>> =
        combine(snapshotFlow { query }, searchable, custom.state, refresh, notifications) { q, items, c, _, n ->
            Inputs(q, items, c, n)
        }
            .mapLatest { computeResults(QueryParser.parse(it.query), it.query, it.items, it.custom, it.notifications) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Everything not hidden. */
    private fun visible(items: List<ResultItem>, c: Custom) = items.filter { it.id !in c.hidden }

    private fun rankVisible(text: String, items: List<ResultItem>, c: Custom, limit: Int = 20): List<ResultItem> {
        val aliasKeys = c.aliases.mapValues { SearchKey(it.value) }
        return Matcher.rank(text, visible(items, c), ::usageOf, limit) { aliasKeys[it.id] }
    }

    init {
        UiSettings.init(app)
        repository.start()
        runCatching { Torch.init(app) }
        // Setting changes (e.g. setup rows on the home list) recompute results.
        viewModelScope.launch { UiSettings.state.collect { refresh.value++ } }
    }

    fun openSettings() {
        val ctx = getApplication<Application>()
        ctx.startActivity(Intent(ctx, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onCleared() {
        repository.stop()
    }

    fun onQueryChange(value: String) {
        query = value
    }

    fun onResume() {
        contacts.invalidate()
        refresh.value++ // notification access may have just been granted
        resumeTick++
    }

    /** Leaving home resets the bar so the next visit starts clean. */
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
        // Granted or not, go ahead: a call falls back to the dialer without CALL_PHONE.
        afterPermission?.also { afterPermission = null }?.invoke()
    }

    /** True if [permission] is missing and was requested; [then] runs after the answer. */
    private fun askFirst(permission: String?, then: () -> Unit): Boolean {
        if (permission == null) return false
        val ctx = getApplication<Application>()
        if (ctx.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return false
        afterPermission = then
        permissionRequest = permission
        return true
    }

    private fun usageOf(item: ResultItem) = usage.count(item.id)

    private suspend fun computeResults(
        parsed: Query,
        raw: String,
        items: List<ResultItem>,
        c: Custom,
        n: Map<String, AppNotifications>,
    ): List<ResultItem> =
        when (parsed) {
            Query.Empty -> homeList(visible(items + people() + savedQueries(c), c), n)
            Query.Hidden -> (items + people() + savedQueries(c)).filter { it.id in c.hidden }
            is Query.Apps -> capPeople(rankVisible(parsed.text, items + savedQueries(c) + people(), c)).ifEmpty { listOf(webSearch(parsed.text)) }
            // Command rows first, then anything whose name matches the whole text ("call of duty").
            is Query.Action -> (commandResults(parsed.command, raw.trim()) +
                rankVisible(raw.trim(), items + savedQueries(c), c, limit = 5)).distinctBy { it.id }
            else -> emptyList()
        }

    /** At most a few contacts among app results, so they don't crowd apps out. */
    private fun capPeople(results: List<ResultItem>, max: Int = 3): List<ResultItem> {
        var people = 0
        return results.filter { it !is PersonEntry || people++ < max }
    }

    /** A contact row's call / WhatsApp / SMS icon. */
    fun runQuickAction(item: ResultItem, action: QuickAction) {
        if (askFirst(action.permission) { doQuickAction(item, action) }) return
        doQuickAction(item, action)
    }

    private fun doQuickAction(item: ResultItem, action: QuickAction) {
        try {
            action.run(getApplication())
            if (item.tracksUsage) {
                usage.increment(item.id, item.usageLabel)
                refresh.value++
            }
            hapticTick++
            query = ""
        } catch (e: Exception) {
            toast(R.string.launch_failed)
        }
    }

    /** Home screen: apps with notifications (newest first), then the most used. */
    private fun homeList(items: List<ResultItem>, n: Map<String, AppNotifications>): List<ResultItem> {
        val notified = items.filterIsInstance<AppEntry>()
            .filter { it.notificationKey in n }
            .distinctBy { it.notificationKey }
            .sortedByDescending { n.getValue(it.notificationKey).latest }
        // Shown top to bottom: pinned items in the user's order, then the most used (closest to the
        // search bar), then apps with notifications. The list is drawn bottom-up, hence the order here.
        val prefs = UiSettings.state.value
        val c = custom.state.value
        val byId = items.associateBy { it.id }
        val pins = c.pins.mapNotNull { byId[it.id] } - notified.toSet()
        val pinnedIds = c.pins.map { it.id }.toSet()
        val frequent = if (!prefs.fillWithFrequent) emptyList() else Matcher.frequent(
            items.filter { it.id !in pinnedIds && it.id !in c.noFrequent && it !in notified },
            ::usageOf,
            limit = (prefs.homeSlots - pins.size).coerceAtLeast(0),
        )
        val setup = if (!UiSettings.state.value.setupRowsOnHome) emptyList() else buildList {
            if (!NotificationWatcher.isEnabled(getApplication())) {
                add(CommandEntry(str(R.string.notifications_enable), glyph = Glyph.BELL, intent = { NotificationWatcher.settingsIntent() }))
            }
        }
        return notified + frequent + pins.reversed() + setup
    }

    fun notificationCount(item: ResultItem, n: Map<String, AppNotifications>): Int =
        (item as? AppEntry)?.let { n[it.notificationKey]?.count } ?: 0

    /** Full text the grey autocomplete suggests for [input], given the current [results]. */
    fun completion(input: String, results: List<ResultItem>): String? {
        val candidates = when (val q = QueryParser.parse(input)) {
            is Query.Apps -> results.filter { it !is CommandEntry }.map { it.label } +
                (CommandParser.verbs + "טיימר" + "timer").map { "$it " }
            is Query.Action -> {
                val target = when (val cmd = q.command) {
                    is Command.Call -> cmd.target
                    is Command.Sms -> cmd.target
                    is Command.WhatsApp -> cmd.target
                    else -> return null
                }
                if (!input.endsWith(target)) return null
                val lead = input.dropLast(target.length)
                results.filterIsInstance<ContactEntry>().flatMap { listOf(lead + it.label, lead + "ל" + it.label) }
            }
            else -> return null
        }
        return Completion.suggest(input, candidates)
    }

    /** The clock app's own main screen (found through who handles "show alarms"), else its alarms list. */
    fun openClock() {
        val ctx = getApplication<Application>()
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val clockPackage = ctx.packageManager.resolveActivity(alarms, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { it != "android" } // "android" = the system chooser, no single clock app
        val main = clockPackage?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
        startSafely(main ?: alarms)
    }

    fun openCalendar() = startSafely(
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time").appendPath(System.currentTimeMillis().toString()).build())
    )

    private fun startSafely(intent: Intent) {
        try {
            getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast(R.string.launch_failed)
        }
    }

    /** Commands run before (most used) or pinned, as items that run again when opened. */
    private fun savedQueries(c: Custom): List<QueryItem> {
        val used = usage.state.value.filter { (id, n) -> n > 0 && QueryItem.isQueryId(id) }.keys
        val pinned = c.pins.filter { QueryItem.isQueryId(it.id) }.associate { it.id to it.label }
        return (used + pinned.keys).distinct().map { id ->
            QueryItem(QueryItem.textOf(id), usage.label(id) ?: pinned[id] ?: QueryItem.textOf(id))
        }
    }

    /** Runs a saved command again, as if it had been typed and Enter pressed. */
    private fun runQuery(text: String) {
        when (val q = QueryParser.parse(text)) {
            is Query.Timer -> startTimer(q.seconds, text)
            is Query.Action -> viewModelScope.launch {
                commandResults(q.command, text).firstOrNull()?.let(::open) ?: toast(R.string.launch_failed)
            }
            else -> toast(R.string.launch_failed)
        }
    }

    /** Command rows for [command], tagged with the typed [text] so using them is remembered. */
    private suspend fun commandResults(command: Command, text: String): List<ResultItem> =
        commandRows(command).map { if (it is CommandEntry) it.withQuery(text) else it }

    private suspend fun commandRows(command: Command): List<ResultItem> = when (command) {
        is Command.Call -> contactResults(command.target, ContactMode.CALL)
        is Command.Sms -> contactResults(command.target, ContactMode.SMS)
        is Command.WhatsApp -> contactResults(command.target, ContactMode.WHATSAPP)
        is Command.Navigate -> listOf(navigateEntry(command.place))
        is Command.WebSearch -> listOf(webSearch(command.text))
        is Command.Alarm -> listOf(alarmEntry(command.hour, command.minute, null))
        is Command.OpenUrl -> listOf(urlEntry(command.url))
    }

    private fun navigateEntry(place: String) =
        CommandEntry(str(R.string.cmd_navigate, place), glyph = Glyph.NAVIGATE, intent = { Intents.navigate(place) })

    private fun alarmEntry(hour: Int, minute: Int, label: String?) =
        CommandEntry(str(R.string.cmd_alarm, "%d:%02d".format(hour, minute)), glyph = Glyph.ALARM, intent = { Intents.alarm(hour, minute, label) })

    private fun urlEntry(url: String) = CommandEntry(str(R.string.cmd_url, url), glyph = Glyph.LINK, intent = { Intents.url(url) })

    private fun numberLabel(mode: ContactMode, who: String) = str(
        when (mode) {
            ContactMode.CALL -> R.string.cmd_call
            ContactMode.SMS -> R.string.cmd_sms
            ContactMode.WHATSAPP -> R.string.cmd_whatsapp
        },
        who,
    )

    private suspend fun contactResults(target: String, mode: ContactMode): List<ResultItem> {
        if (CommandParser.isPhoneNumber(target)) {
            val ctx = getApplication<Application>()
            val intent: () -> Intent = when (mode) {
                ContactMode.WHATSAPP -> { { WhatsApp.linkIntent(ctx, target, null) } }
                ContactMode.CALL -> { { Intents.call(ctx, target) } }
                else -> { { Intents.callOrSms(target, sms = true) } }
            }
            val permission = if (mode == ContactMode.CALL) Manifest.permission.CALL_PHONE else null
            return listOf(CommandEntry(numberLabel(mode, target), glyph = mode.glyph, permission = permission, intent = intent))
        }
        if (!contacts.hasPermission()) {
            return listOf(PermissionEntry(str(R.string.contacts_permission), Manifest.permission.READ_CONTACTS))
        }
        return findContacts(target, mode)
    }

    /** Contact records wrapped for the regular search, rebuilt only when the contact list changes. */
    private var peopleCache: Pair<List<ContactRecord>, List<PersonEntry>>? = null

    private suspend fun people(): List<PersonEntry> {
        if (!contacts.hasPermission()) return emptyList()
        val records = withContext(Dispatchers.IO) { contacts.load() }
        peopleCache?.let { (cached, entries) -> if (cached === records) return entries }
        return records.map(::PersonEntry).also { peopleCache = records to it }
    }

    private suspend fun findContacts(target: String, mode: ContactMode, limit: Int = 6): List<ContactEntry> {
        val entries = withContext(Dispatchers.IO) { contacts.load() }.map { ContactEntry(it, mode) }
        // "התקשר לדני" → try both "לדני" and "דני".
        val variants = listOf(target, CommandParser.stripHebrewPrefix(target, 'ל')).distinct()
        return variants.flatMap { Matcher.rank(it, entries, ::usageOf, limit) }.distinctBy { it.id }.take(limit)
    }

    private fun webSearch(text: String) = CommandEntry(
        glyph = Glyph.SEARCH,
        label = str(R.string.cmd_search, text),
        intent = { Intents.webSearch(text) },
        fallback = { Intents.webSearchFallback(text) },
    )

    /** Enter on the keyboard. */
    fun submit() {
        when (val q = QueryParser.parse(query)) {
            Query.Empty -> Unit
            Query.Settings -> {
                openSettings()
                query = ""
            }
            Query.Hidden -> Unit
            is Query.Timer -> startTimer(q.seconds, query.trim())
            is Query.Apps, is Query.Action -> results.value.firstOrNull()?.let(::open)
        }
    }

    fun open(item: ResultItem) {
        if (item is QueryItem) {
            runQuery(item.text)
            return
        }
        if (item is PermissionEntry) {
            permissionRequest = item.requested
            return
        }
        if (askFirst(item.permission) { doOpen(item) }) return
        doOpen(item)
    }

    private fun doOpen(item: ResultItem) {
        try {
            item.open(getApplication())
            if (item.tracksUsage) {
                usage.increment(item.id, item.usageLabel)
                refresh.value++
            }
            hapticTick++
            query = ""
        } catch (e: Exception) {
            toast(R.string.launch_failed)
            repository.reload()
        }
    }

    fun onLongPress(item: ResultItem) {
        if (item.customizable) optionsFor = item
    }

    fun aliasOf(item: ResultItem): String = custom.state.value.aliases[item.id].orEmpty()

    fun isHidden(item: ResultItem): Boolean = item.id in custom.state.value.hidden

    fun isPinned(item: ResultItem): Boolean = custom.isPinned(item.id)

    fun togglePin(item: ResultItem) {
        if (isPinned(item)) custom.unpin(item.id) else custom.pin(item.id, item.usageLabel)
        closeOptions()
    }

    fun saveAlias(item: ResultItem, alias: String) {
        custom.setAlias(item.id, alias)
        closeOptions()
    }

    fun toggleHidden(item: ResultItem) {
        custom.setHidden(item.id, !isHidden(item))
        closeOptions()
    }

    fun openInfo(item: ResultItem) {
        closeOptions()
        runCatching { item.openInfo(getApplication()) }
    }

    fun closeOptions() {
        optionsFor = null
        resumeTick++ // bring the keyboard back
    }

    private fun startTimer(seconds: Int, text: String) {
        if (TimerAction.start(getApplication(), seconds)) {
            usage.increment(QueryItem.idFor(text), str(R.string.timer_preview, TimerParser.describe(seconds)))
            refresh.value++
            toast(str(R.string.timer_started, TimerParser.describe(seconds)))
            hapticTick++
            query = ""
        } else {
            toast(R.string.timer_failed)
        }
    }

    private fun str(@StringRes res: Int, vararg args: Any): String = getApplication<Application>().getString(res, *args)

    private fun toast(@StringRes res: Int) = toast(str(res))

    private fun toast(text: String) {
        Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()
    }
}
