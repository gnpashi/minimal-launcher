package com.minimal.launcher.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppNotifications(val count: Int, val latest: Long)

/**
 * Tracks which apps have active notifications so the home list can put them first with a badge.
 * Only counts: it never reads notification text.
 */
class NotificationWatcher : NotificationListenerService() {
    override fun onListenerConnected() = publish()

    override fun onListenerDisconnected() {
        _state.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification) = publish()

    private fun publish() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        _state.value = active
            // Skip ongoing ones (music, navigation, foreground services) and our own.
            .filter { it.isClearable && it.packageName != packageName }
            .groupBy { key(it.packageName, it.user) }
            .mapValues { (_, list) ->
                val count = list.count { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
                AppNotifications(count.coerceAtLeast(1), list.maxOf { it.postTime })
            }
    }

    companion object {
        private val _state = MutableStateFlow<Map<String, AppNotifications>>(emptyMap())
        val state: StateFlow<Map<String, AppNotifications>> = _state.asStateFlow()

        fun key(packageName: String, user: UserHandle) = "$packageName@${user.hashCode()}"

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            val me = ComponentName(context, NotificationWatcher::class.java)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        fun settingsIntent(): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
