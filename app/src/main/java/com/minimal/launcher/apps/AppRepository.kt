package com.minimal.launcher.apps

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.minimal.launcher.R
import com.minimal.launcher.results.ResultItem
import com.minimal.launcher.search.SearchKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppEntry(
    override val id: String,
    override val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** "עבודה" for work-profile apps. */
    override val subtitle: String? = null,
) : ResultItem {
    override val keys = listOf(SearchKey(label))
    /** The package name lets English typing find an app whose label is in Hebrew. */
    override val secondaryKeys = listOf(SearchKey(component.packageName))
    override val customizable = true
    override val hasInfo = true

    /** Matches [com.minimal.launcher.notifications.NotificationWatcher.key]. */
    val notificationKey = "${component.packageName}@${user.hashCode()}"

    override fun open(context: Context) {
        context.getSystemService(LauncherApps::class.java).startMainActivity(component, user, null, null)
    }

    override fun openInfo(context: Context) {
        context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(component, user, null, null)
    }
}

/** An app shortcut (long-press menu item, e.g. a pinned WhatsApp chat). Needs to be the default launcher. */
class ShortcutEntry(private val info: ShortcutInfo, appLabel: String?) : ResultItem {
    override val id = "sc:${info.`package`}/${info.id}@${info.userHandle.hashCode()}"
    override val label = (info.shortLabel ?: info.longLabel ?: info.id).toString()
    override val subtitle = appLabel
    override val keys = listOfNotNull(info.shortLabel, info.longLabel)
        .map { SearchKey(it.toString()) }
        .ifEmpty { listOf(SearchKey(label)) }
    override val customizable = true
    override val hasInfo = info.activity != null

    override fun open(context: Context) {
        context.getSystemService(LauncherApps::class.java).startShortcut(info, null, null)
    }

    override fun openInfo(context: Context) {
        val activity = info.activity ?: return
        context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(activity, info.userHandle, null, null)
    }
}

class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _shortcuts = MutableStateFlow<List<ShortcutEntry>>(emptyList())
    val shortcuts: StateFlow<List<ShortcutEntry>> = _shortcuts.asStateFlow()

    private var reloadJob: Job? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onShortcutsChanged(packageName: String, shortcuts: List<ShortcutInfo>, user: UserHandle) = reload()
    }

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    fun reload() {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            val apps = withContext(Dispatchers.IO) { loadApps() }
            _apps.value = apps
            _shortcuts.value = withContext(Dispatchers.IO) { loadShortcuts(apps) }
        }
    }

    private fun loadApps(): List<AppEntry> = loadAppEntries(context)

    private fun loadShortcuts(apps: List<AppEntry>): List<ShortcutEntry> {
        val canRead = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        if (!canRead) return emptyList()
        val appLabels = apps.associate { (it.component.packageName to it.user) to it.label }
        val query = LauncherApps.ShortcutQuery().setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
        )
        return launcherApps.profiles.flatMap { user ->
            runCatching { launcherApps.getShortcuts(query, user) }.getOrNull().orEmpty()
                .filter { it.isEnabled }
                .map { ShortcutEntry(it, appLabels[it.`package` to user]) }
        }
    }
}

/** Launchable apps of every profile (work apps marked), without this launcher. Blocking. */
fun loadAppEntries(context: Context): List<AppEntry> {
    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val userManager = context.getSystemService(UserManager::class.java)
    val me = Process.myUserHandle()
    return launcherApps.profiles.flatMap { user ->
        val serial = userManager.getSerialNumberForUser(user)
        val isWork = user != me
        launcherApps.getActivityList(null, user).map { info ->
            val component = info.componentName
            AppEntry(
                "${component.flattenToShortString()}@$serial",
                info.label.toString(),
                component,
                user,
                subtitle = if (isWork) context.getString(R.string.work_profile) else null,
            )
        }
    }
        .filter { it.component.packageName != context.packageName }
        .sortedBy { it.label.lowercase() }
}
