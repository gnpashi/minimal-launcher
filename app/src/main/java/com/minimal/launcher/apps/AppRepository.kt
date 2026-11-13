package com.minimal.launcher.apps

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppEntry(
    /** Stable id: component + user serial. Used for usage counts. */
    val key: String,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** Pre-normalized search terms. */
    val searchLabel: String,
    val searchPackage: String,
)

class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload()
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

    fun start() {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun stop() {
        launcherApps.unregisterCallback(callback)
    }

    fun reload() {
        scope.launch {
            _apps.value = withContext(Dispatchers.IO) { load() }
        }
    }

    private fun load(): List<AppEntry> {
        val me = Process.myUserHandle()
        return launcherApps.profiles.flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            val isWork = user != me
            launcherApps.getActivityList(null, user).map { info ->
                val label = info.label.toString().let { if (isWork) "$it 💼" else it }
                val component = info.componentName
                AppEntry(
                    key = "${component.flattenToShortString()}@$serial",
                    label = label,
                    component = component,
                    user = user,
                    searchLabel = AppMatcher.normalize(label),
                    searchPackage = AppMatcher.normalize(component.packageName),
                )
            }
        }
            .filter { it.component.packageName != context.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(entry: AppEntry) {
        launcherApps.startMainActivity(entry.component, entry.user, null, null)
    }

    fun openAppInfo(entry: AppEntry) {
        launcherApps.startAppDetailsActivity(entry.component, entry.user, null, null)
    }
}
