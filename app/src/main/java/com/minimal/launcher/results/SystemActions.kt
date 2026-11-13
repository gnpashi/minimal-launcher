package com.minimal.launcher.results

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.minimal.launcher.SettingsActivity
import com.minimal.launcher.search.SearchKey
import com.minimal.launcher.system.SystemControl

/** A built-in action found by name, in Hebrew or English, alongside apps. */
class ActionEntry(
    override val id: String,
    override val label: String,
    override val subtitle: String?,
    aliases: List<String>,
    private val run: (Context) -> Unit,
) : ResultItem {
    override val keys = (listOf(label) + aliases).map(::SearchKey)
    override val customizable = true
    override fun open(context: Context) = run(context)
}

object SystemActions {
    private fun activity(action: String): (Context) -> Unit = {
        it.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private const val SETTINGS = "הגדרות"

    private fun system(name: String): (Context) -> Unit = { SystemControl.performOrSetup(it, name) }

    /** Need the accessibility service; entries for actions this Android version lacks are skipped. */
    private val systemEntries = listOf(
        ActionEntry("act:lock", "נעילת מסך", "מערכת", listOf("נעל", "lock", "lock screen"), system("lock_screen")) to "lock_screen",
        ActionEntry("act:shade", "התראות", "מערכת", listOf("notifications", "מגירת התראות"), system("notifications")) to "notifications",
        ActionEntry("act:quick", "הגדרות מהירות", "מערכת", listOf("quick settings"), system("quick_settings")) to "quick_settings",
        ActionEntry("act:recents", "אפליקציות אחרונות", "מערכת", listOf("אחרונות", "recents", "recent apps"), system("recents")) to "recents",
        ActionEntry("act:previous", "אפליקציה קודמת", "מערכת", listOf("הקודמת", "previous app", "last app"), system("previous_app")) to "previous_app",
        ActionEntry("act:power", "תפריט כיבוי", "מערכת", listOf("כיבוי", "הפעלה מחדש", "power", "restart"), system("power_menu")) to "power_menu",
    ).filter { it.second in SystemControl.names }.map { it.first }

    val all: List<ActionEntry> = systemEntries + listOf(
        ActionEntry("act:minimal", "הגדרות Minimal", null, listOf("minimal settings", "launcher settings", "הגדרות לאנצ'ר", "הגדרות מינימל")) {
            it.startActivity(Intent(it, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        },
        ActionEntry("act:torch", "פנס", "הדלקה / כיבוי", listOf("flashlight", "torch", "flash"), Torch::toggle),
        ActionEntry("act:wifi", "Wi-Fi", SETTINGS, listOf("wifi", "וויפיי", "וייפיי", "אינטרנט", "רשת אלחוטית"), activity(Settings.ACTION_WIFI_SETTINGS)),
        ActionEntry("act:bluetooth", "Bluetooth", SETTINGS, listOf("בלוטות'", "בלוטוס", "bt"), activity(Settings.ACTION_BLUETOOTH_SETTINGS)),
        ActionEntry("act:network", "רשת ונתונים", SETTINGS, listOf("mobile data", "data", "network", "סלולר", "נתונים", "hotspot", "נקודה חמה"), activity(Settings.ACTION_WIRELESS_SETTINGS)),
        ActionEntry("act:airplane", "מצב טיסה", SETTINGS, listOf("airplane mode", "flight mode"), activity(Settings.ACTION_AIRPLANE_MODE_SETTINGS)),
        ActionEntry("act:location", "מיקום", SETTINGS, listOf("location", "gps"), activity(Settings.ACTION_LOCATION_SOURCE_SETTINGS)),
        ActionEntry("act:display", "תצוגה", SETTINGS, listOf("display", "בהירות", "brightness", "מסך"), activity(Settings.ACTION_DISPLAY_SETTINGS)),
        ActionEntry("act:sound", "צלילים", SETTINGS, listOf("sound", "volume", "עוצמה", "רינגטון", "ringtone"), activity(Settings.ACTION_SOUND_SETTINGS)),
        ActionEntry("act:dnd", "נא לא להפריע", SETTINGS, listOf("do not disturb", "dnd", "שקט"), activity("android.settings.ZEN_MODE_SETTINGS")),
        ActionEntry("act:battery", "סוללה", SETTINGS, listOf("battery", "חיסכון בסוללה"), activity(Intent.ACTION_POWER_USAGE_SUMMARY)),
        ActionEntry("act:nfc", "NFC", SETTINGS, listOf("nfc", "תשלום בטלפון"), activity(Settings.ACTION_NFC_SETTINGS)),
        ActionEntry("act:apps", "ניהול אפליקציות", SETTINGS, listOf("apps", "applications", "אפליקציות"), activity(Settings.ACTION_APPLICATION_SETTINGS)),
        ActionEntry("act:home", "אפליקציית בית", SETTINGS, listOf("launcher", "home app", "לאנצ'ר", "default apps"), activity(Settings.ACTION_HOME_SETTINGS)),
        ActionEntry("act:storage", "אחסון", SETTINGS, listOf("storage", "זיכרון"), activity(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)),
        ActionEntry("act:notif_access", "גישה להתראות", SETTINGS, listOf("notification access"), activity(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)),
        ActionEntry("act:assistant", "עוזר דיגיטלי", SETTINGS, listOf("assistant", "default apps", "אפליקציות ברירת מחדל"), activity(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)),
        ActionEntry("act:a11y", "נגישות", SETTINGS, listOf("accessibility"), activity(Settings.ACTION_ACCESSIBILITY_SETTINGS)),
        ActionEntry("act:settings", "הגדרות", "מערכת", listOf("settings"), activity(Settings.ACTION_SETTINGS)),
        ActionEntry("act:camera", "מצלמה", "צילום", listOf("camera", "photo", "תמונה"), activity(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ActionEntry("act:video", "וידאו", "מצלמה", listOf("video", "סרטון"), activity(MediaStore.INTENT_ACTION_VIDEO_CAMERA)),
        ActionEntry("act:alarms", "שעונים מעוררים", "שעון", listOf("alarms", "alarm clock"), activity(AlarmClock.ACTION_SHOW_ALARMS)),
        ActionEntry("act:timers", "טיימרים", "שעון", listOf("timers"), activity(AlarmClock.ACTION_SHOW_TIMERS)),
        ActionEntry("act:dialer", "חייגן", "טלפון", listOf("dialer", "phone", "טלפון"), activity(Intent.ACTION_DIAL)),
    )
}

/** Flashlight toggle without opening any app. */
object Torch {
    @Volatile private var on = false
    private var registered = false

    /** Call once early so the current torch state is known before the first toggle. */
    fun init(context: Context) {
        if (registered) return
        val camera = context.getSystemService(CameraManager::class.java) ?: return
        camera.registerTorchCallback(object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                on = enabled
            }
        }, Handler(Looper.getMainLooper()))
        registered = true
    }

    fun toggle(context: Context) {
        init(context)
        val camera = context.getSystemService(CameraManager::class.java)
        val id = camera.cameraIdList.firstOrNull {
            camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: throw IllegalStateException("no flash")
        camera.setTorchMode(id, !on)
        on = !on
    }
}
