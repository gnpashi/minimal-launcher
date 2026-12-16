package com.minimal.launcher.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.produceState
import com.minimal.launcher.apps.AppEntry
import com.minimal.launcher.apps.Customizations
import com.minimal.launcher.apps.UsageStore
import com.minimal.launcher.apps.loadAppEntries
import com.minimal.launcher.results.SystemActions
import com.minimal.launcher.results.Glyph
import com.minimal.launcher.search.Matcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.minimal.launcher.R
import com.minimal.launcher.agent.AgentSettings
import com.minimal.launcher.agent.ChatStore
import com.minimal.launcher.notifications.NotificationWatcher
import com.minimal.launcher.settings.UiPrefs
import com.minimal.launcher.settings.UiSettings
import com.minimal.launcher.system.SystemControl

@Composable
fun SettingsScreen(agent: AgentSettings) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val prefs by UiSettings.state.collectAsState()
    // Permission states are re-read whenever we come back from a system settings screen.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val set: ((UiPrefs) -> UiPrefs) -> Unit = UiSettings::update

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0E))
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Gutter, vertical = 24.dp),
    ) {
        Text(stringResource(R.string.settings_screen_title), fontSize = 30.sp, fontWeight = FontWeight.Light, color = palette.fg)

        Section(R.string.section_agent)
        AgentFields(agent)

        Section(R.string.section_look)
        Text(stringResource(R.string.pref_font), color = palette.fg, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            AppFont.entries.forEach { font ->
                val selected = prefs.font == font.id
                Text(
                    text = font.displayName + " · אבג",
                    fontFamily = font.family,
                    fontSize = 17.sp,
                    color = if (selected) palette.accent else palette.secondary,
                    modifier = Modifier
                        .clickable { set { it.copy(font = font.id) } }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }
        }
        SwitchRow(R.string.pref_blur, prefs.blur, note = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) R.string.pref_blur_note else null) { v -> set { it.copy(blur = v) } }
        Text(stringResource(R.string.pref_dim), color = palette.fg, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp))
        Slider(value = prefs.dim, onValueChange = { v -> set { it.copy(dim = v) } }, valueRange = 0f..0.8f)
        SwitchRow(R.string.pref_wallpaper_accent, prefs.wallpaperAccent) { v -> set { it.copy(wallpaperAccent = v) } }
        SwitchRow(R.string.pref_adaptive_text, prefs.adaptiveText) { v -> set { it.copy(adaptiveText = v) } }
        SwitchRow(R.string.pref_clock, prefs.showClock) { v -> set { it.copy(showClock = v) } }

        Section(R.string.section_motion)
        SwitchRow(R.string.pref_animations, prefs.animations) { v -> set { it.copy(animations = v) } }
        SwitchRow(R.string.pref_haptics, prefs.haptics) { v -> set { it.copy(haptics = v) } }

        Section(R.string.section_pins)
        PinnedApps()

        Section(R.string.section_home)
        SwitchRow(R.string.pref_badge_count, prefs.badgeCount) { v -> set { it.copy(badgeCount = v) } }
        SwitchRow(R.string.pref_setup_rows, prefs.setupRowsOnHome) { v -> set { it.copy(setupRowsOnHome = v) } }
        SwitchRow(R.string.pref_auto_keyboard, prefs.autoKeyboard) { v -> set { it.copy(autoKeyboard = v) } }
        Text(stringResource(R.string.hidden_hint), color = palette.faint, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))

        Section(R.string.section_gestures)
        SwitchRow(R.string.pref_swipe_down, prefs.swipeDownNotifications) { v -> set { it.copy(swipeDownNotifications = v) } }
        SwitchRow(R.string.pref_double_tap, prefs.doubleTapLock) { v -> set { it.copy(doubleTapLock = v) } }

        Section(R.string.section_permissions)
        // `tick` is read so these rows refresh after returning from system settings.
        key(tick) {
            PermissionRow(R.string.perm_notifications, NotificationWatcher.isEnabled(context)) {
                context.startActivity(NotificationWatcher.settingsIntent())
            }
            PermissionRow(R.string.perm_accessibility, SystemControl.isEnabled()) {
                context.startActivity(SystemControl.settingsIntent())
            }
            PermissionRow(
                R.string.perm_contacts,
                context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED,
            ) { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
            PermissionRow(
                R.string.perm_calls,
                context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED,
            ) { contactsLauncher.launch(Manifest.permission.CALL_PHONE) }
            PermissionRow(R.string.perm_assistant, roleHeld(context, "android.app.role.ASSISTANT")) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            }
            PermissionRow(R.string.perm_home, roleHeld(context, "android.app.role.HOME")) {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        }
        Spacer(Modifier.heightIn(min = 32.dp))
    }
}

/** null = unknown (before Android 10). */
private fun roleHeld(context: Context, role: String): Boolean? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val rm = context.getSystemService(RoleManager::class.java) ?: return null
    return runCatching { rm.isRoleAvailable(role) && rm.isRoleHeld(role) }.getOrNull()
}

@Composable
private fun AgentFields(agent: AgentSettings) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    var endpoint by remember { mutableStateOf(agent.endpoint) }
    var token by remember { mutableStateOf("") }
    var hasToken by remember { mutableStateOf(agent.hasToken) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = { Text(stringResource(R.string.settings_endpoint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            supportingText = if (endpoint.isNotBlank() && !endpoint.trim().startsWith("https://")) {
                { Text(stringResource(R.string.settings_https_warning)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text(stringResource(R.string.settings_token)) },
            placeholder = if (hasToken) {
                { Text(stringResource(R.string.settings_token_saved)) }
            } else null,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Row {
            TextButton(onClick = {
                agent.endpoint = endpoint
                if (token.isNotBlank()) {
                    agent.token = token
                    token = ""
                    hasToken = true
                }
                ChatStore.conversationId = null
                Toast.makeText(context, R.string.settings_saved, Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.settings_save), color = palette.accent) }
            if (hasToken) {
                TextButton(onClick = {
                    agent.token = ""
                    hasToken = false
                }) { Text(stringResource(R.string.settings_clear_token), color = palette.secondary) }
            }
        }
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        color = LocalPalette.current.accent,
        fontSize = 13.sp,
        modifier = Modifier.padding(top = 32.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchRow(title: Int, checked: Boolean, note: Int? = null, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onChange(!checked) },
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), color = palette.fg, fontSize = 17.sp)
            note?.let { Text(stringResource(it), color = palette.faint, fontSize = 12.sp) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PermissionRow(title: Int, granted: Boolean?, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick),
    ) {
        Text(stringResource(title), color = palette.fg, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(
            stringResource(
                when (granted) {
                    true -> R.string.perm_on
                    false -> R.string.perm_off
                    null -> R.string.perm_choose
                }
            ),
            color = if (granted == true) palette.accent else palette.secondary,
            fontSize = 14.sp,
        )
    }
}

/**
 * Home screen apps: pinned (reorder / remove / add), then the automatic "most used" fill, shown as it
 * is right now with pin / remove per item, and the items removed from it (restorable).
 */
@Composable
private fun PinnedApps() {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val custom by Customizations.state.collectAsState()
    val prefs by UiSettings.state.collectAsState()
    val usage by UsageStore.state.collectAsState()
    var adding by remember { mutableStateOf(false) }
    // Labels for items used before labels were recorded: installed apps + built-in actions.
    val knownLabels by produceState(emptyMap<String, String>()) {
        value = withContext(Dispatchers.IO) {
            loadAppEntries(context).associate { it.id to it.label } + SystemActions.all.associate { it.id to it.label }
        }
    }
    fun labelOf(id: String) = UsageStore.label(id) ?: knownLabels[id]

    Text(stringResource(R.string.pins_title), color = palette.fg, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
    if (custom.pins.isEmpty()) {
        Text(stringResource(R.string.pins_empty), color = palette.faint, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
    }
    custom.pins.forEachIndexed { index, pin ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(pin.label, color = palette.fg, fontSize = 17.sp, modifier = Modifier.weight(1f))
            GlyphButton(Glyph.UP, enabled = index > 0) { Customizations.move(pin.id, -1) }
            GlyphButton(Glyph.DOWN, enabled = index < custom.pins.lastIndex) { Customizations.move(pin.id, +1) }
            GlyphButton(Glyph.CLOSE) { Customizations.unpin(pin.id) }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { adding = true },
    ) {
        Icon(Glyph.PLUS.vector, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.pins_add), color = palette.accent, fontSize = 17.sp, modifier = Modifier.padding(start = 12.dp))
    }
    if (adding) AddPinDialog(onDismiss = { adding = false })

    SwitchRow(R.string.pref_fill_frequent, prefs.fillWithFrequent) { v -> UiSettings.update { it.copy(fillWithFrequent = v) } }
    Text(
        stringResource(R.string.pref_home_slots, prefs.homeSlots),
        color = palette.fg,
        fontSize = 17.sp,
        modifier = Modifier.padding(top = 8.dp),
    )
    Slider(
        value = prefs.homeSlots.toFloat(),
        onValueChange = { v -> UiSettings.update { it.copy(homeSlots = v.toInt()) } },
        valueRange = 3f..14f,
        steps = 10,
    )

    if (prefs.fillWithFrequent) {
        val pinnedIds = custom.pins.map { it.id }.toSet()
        val room = (prefs.homeSlots - custom.pins.size).coerceAtLeast(0)
        val frequent = usage.entries
            .filter { (id, n) -> n > 0 && id !in pinnedIds && id !in custom.noFrequent && id !in custom.hidden && labelOf(id) != null }
            .sortedByDescending { it.value }
            .take(room)
        Text(stringResource(R.string.frequent_now), color = palette.fg, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp))
        if (frequent.isEmpty()) {
            Text(stringResource(R.string.frequent_empty), color = palette.faint, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        }
        frequent.forEach { (id, n) ->
            val label = labelOf(id).orEmpty()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(label, color = palette.fg, fontSize = 17.sp)
                    Text(stringResource(R.string.frequent_opens, n), color = palette.faint, fontSize = 12.sp)
                }
                GlyphButton(Glyph.PIN) { Customizations.pin(id, label) }
                GlyphButton(Glyph.CLOSE) { Customizations.setNoFrequent(id, true) }
            }
        }
    }

    if (custom.noFrequent.isNotEmpty()) {
        Text(stringResource(R.string.frequent_removed), color = palette.fg, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp))
        custom.noFrequent.sortedBy { labelOf(it).orEmpty() }.forEach { id ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(labelOf(id) ?: id, color = palette.secondary, fontSize = 17.sp, modifier = Modifier.weight(1f))
                GlyphButton(Glyph.RESTORE) { Customizations.setNoFrequent(id, false) }
            }
        }
    }
}

@Composable
private fun GlyphButton(glyph: Glyph, enabled: Boolean = true, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Icon(
        glyph.vector,
        contentDescription = null,
        tint = if (enabled) palette.secondary else palette.faint.copy(alpha = 0.15f),
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp)
            .size(20.dp),
    )
}

/** Pick an installed app to add to the home screen; type to filter. */
@Composable
private fun AddPinDialog(onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val apps by produceState(emptyList<AppEntry>()) { value = withContext(Dispatchers.IO) { loadAppEntries(context) } }
    val custom by Customizations.state.collectAsState()
    var filter by remember { mutableStateOf("") }
    val shown = remember(apps, filter, custom.pins) {
        val pinned = custom.pins.map { it.id }.toSet()
        val available = apps.filter { it.id !in pinned }
        if (filter.isBlank()) available else Matcher.rank(filter, available, { 0 }, limit = 50)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pins_add)) },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    items(shown, key = { it.id }) { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable { Customizations.pin(app.id, app.label) },
                        ) {
                            Text(app.label, color = palette.fg, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            app.subtitle?.let { Text(it, color = palette.faint, fontSize = 12.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.pins_done)) }
        },
    )
}

