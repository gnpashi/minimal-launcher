package com.minimal.launcher.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimal.launcher.ChatMessage
import com.minimal.launcher.LauncherViewModel
import com.minimal.launcher.R
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.query.TimerParser
import com.minimal.launcher.results.Glyph
import com.minimal.launcher.results.QuickAction
import com.minimal.launcher.results.ResultItem
import com.minimal.launcher.search.Completion
import com.minimal.launcher.settings.UiPrefs
import com.minimal.launcher.settings.UiSettings

/** Side margin shared by the clock, the list and the search field, so everything sits on one line. */
internal val Gutter = 24.dp

@Composable
fun LauncherScreen(vm: LauncherViewModel) {
    val palette = LocalPalette.current
    val prefs by UiSettings.state.collectAsState()
    val query = vm.query
    val parsed = remember(query) { QueryParser.parse(query) }
    val results by vm.results.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val badge: (ResultItem) -> Int = { vm.notificationCount(it, notifications) }
    val completion = remember(query, results) { vm.completion(query, results) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.onPermissionResult()
    }
    LaunchedEffect(vm.permissionRequest) {
        vm.permissionRequest?.let {
            vm.permissionRequest = null
            permissionLauncher.launch(it)
        }
    }
    Haptics(vm.hapticTick, prefs.haptics)

    val list: @Composable (List<ResultItem>, Boolean) -> Unit = { items, highlight ->
        ResultList(items, highlight, prefs, badge, onOpen = vm::open, onLongPress = vm::onLongPress, onQuick = vm::runQuickAction)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.scrim.copy(alpha = prefs.dim))
            // Gestures on empty space (lists and the field consume their own touches).
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { vm.onDoubleTap() }) }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 100.dp.toPx()) vm.onSwipeDown() },
                ) { _, amount -> total += amount }
            }
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = Gutter),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
            // Cross-fade only between kinds of screen (home / results / chat…), not on every keystroke.
            val fade = if (prefs.animations) 160 else 0
            AnimatedContent(
                targetState = parsed,
                contentKey = { it::class },
                transitionSpec = { fadeIn(tween(fade)) togetherWith fadeOut(tween(fade)) },
                label = "mode",
            ) { state ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                    when (state) {
                        is Query.Agent -> ChatPanel(vm.chat)
                        is Query.Timer -> Hint(
                            stringResource(R.string.timer_preview, TimerParser.describe(state.seconds)),
                            bright = true,
                            glyph = Glyph.TIMER,
                        )
                        Query.Settings -> Hint(stringResource(R.string.settings_preview), bright = true, glyph = Glyph.SETTINGS)
                        Query.Empty -> Column(Modifier.fillMaxSize()) {
                            if (prefs.showClock) Clock(vm.resumeTick, onClockClick = vm::openClock, onDateClick = vm::openCalendar, onLongPress = vm::openSettings)
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                                if (results.isEmpty()) Hint(stringResource(R.string.empty_hint)) else list(results, false)
                            }
                        }
                        Query.Hidden -> if (results.isEmpty()) Hint(stringResource(R.string.hidden_empty)) else list(results, false)
                        is Query.Apps, is Query.Action -> list(results, true)
                    }
                }
            }
        }
        vm.screenAttachment?.takeIf { parsed is Query.Agent }?.let { screen ->
            AttachmentLine(stringResource(R.string.screen_attached, screen.appLabel), onClick = vm::dropScreen)
        }
        SearchBar(
            value = query,
            completion = completion,
            onValueChange = vm::onQueryChange,
            onSubmit = vm::submit,
            busy = vm.agentBusy,
            resumeTick = vm.resumeTick,
            autoKeyboard = prefs.autoKeyboard,
        )
    }

    vm.optionsFor?.let { item ->
        ItemOptionsDialog(
            label = item.label,
            alias = vm.aliasOf(item),
            hidden = vm.isHidden(item),
            pinned = vm.isPinned(item),
            hasInfo = item.hasInfo,
            onSaveAlias = { vm.saveAlias(item, it) },
            onTogglePin = { vm.togglePin(item) },
            onToggleHidden = { vm.toggleHidden(item) },
            onInfo = { vm.openInfo(item) },
            onDismiss = vm::closeOptions,
        )
    }
}

/** A light tick whenever [tick] goes up. */
@Composable
internal fun Haptics(tick: Int, enabled: Boolean) {
    val view = LocalView.current
    LaunchedEffect(tick) {
        if (tick > 0 && enabled) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.KEYBOARD_TAP
            view.performHapticFeedback(type)
        }
    }
}

@Composable
internal fun AttachmentLine(text: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
    ) {
        Icon(Glyph.SCREEN.vector, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
        Text(text, color = palette.accent, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SearchBar(
    value: String,
    completion: String?,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    busy: Boolean,
    resumeTick: Int,
    autoKeyboard: Boolean,
) {
    val palette = LocalPalette.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(resumeTick) {
        if (autoKeyboard) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }

    // TextFieldValue so text set from outside (autocomplete, clearing) puts the cursor at the end.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))

    val ghost = Completion.ghost(value, completion)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        BasicTextField(
            value = field,
            onValueChange = {
                field = it
                if (it.text != value) onValueChange(it.text)
            },
            singleLine = true,
            textStyle = TextStyle(color = palette.fg, fontSize = 22.sp, fontFamily = LocalAppFont.current),
            cursorBrush = SolidColor(palette.accent),
            visualTransformation = GhostTransformation(ghost, palette.faint),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.key == Key.Tab && event.type == KeyEventType.KeyDown && ghost.isNotEmpty()) {
                        completion?.let(onValueChange)
                        true
                    } else false
                },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(stringResource(R.string.search_hint), color = palette.faint, fontSize = 22.sp)
                    }
                    inner()
                }
            },
        )
        if (busy) CircularProgressIndicator(Modifier.size(16.dp), color = palette.accent, strokeWidth = 1.5.dp)
    }
}

/** Draws [ghost] faintly after the typed text; the cursor and editing only ever touch the real text. */
private class GhostTransformation(private val ghost: String, private val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ghost.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val shown = buildAnnotatedString {
            append(text)
            withStyle(SpanStyle(color = color)) { append(ghost) }
        }
        val length = text.length
        return TransformedText(shown, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(length)
        })
    }

    override fun equals(other: Any?) = other is GhostTransformation && other.ghost == ghost && other.color == color
    override fun hashCode() = ghost.hashCode() * 31 + color.hashCode()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultList(
    items: List<ResultItem>,
    highlightFirst: Boolean,
    prefs: UiPrefs,
    badge: (ResultItem) -> Int,
    onOpen: (ResultItem) -> Unit,
    onLongPress: (ResultItem) -> Unit,
    onQuick: (ResultItem, QuickAction) -> Unit,
) {
    val palette = LocalPalette.current
    // Best match sits right above the search bar, closest to the thumb.
    LazyColumn(reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            val target = when {
                !highlightFirst -> palette.fg.copy(alpha = 0.85f)
                index == 0 -> palette.fg
                else -> palette.secondary
            }
            val color by animateColorAsState(target, tween(if (prefs.animations) 140 else 0), label = "row")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .then(if (prefs.animations) Modifier.animateItem() else Modifier)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .combinedClickable(onClick = { onOpen(item) }, onLongClick = { onLongPress(item) }),
            ) {
                item.glyph?.let {
                    Icon(it.vector, contentDescription = null, tint = color, modifier = Modifier.padding(end = 14.dp).size(20.dp))
                }
                // The name takes all the room up to the icons, so icons always sit at the row's edge;
                // long names wrap instead of being cut. The subtitle flows right after the name.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                ) {
                    val subtitleColor = palette.faint
                    Text(
                        text = buildAnnotatedString {
                            append(item.label)
                            item.subtitle?.let {
                                withStyle(SpanStyle(color = subtitleColor, fontSize = 13.sp)) { append("   $it") }
                            }
                        },
                        color = color,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    badge(item).takeIf { it > 0 }?.let { count ->
                        if (prefs.badgeCount) {
                            Text("$count", color = palette.accent, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
                        } else {
                            Box(Modifier.padding(start = 10.dp).size(6.dp).background(palette.accent, CircleShape))
                        }
                    }
                }
                if (item.quickActions.isNotEmpty()) {
                    item.quickActions.forEach { action ->
                        Icon(
                            action.glyph.vector,
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier
                                .clickable { onQuick(item, action) }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatPanel(chat: List<ChatMessage>, emptyHint: String = stringResource(R.string.agent_hint)) {
    val palette = LocalPalette.current
    if (chat.isEmpty()) {
        Hint(emptyHint)
        return
    }
    SelectionContainer {
        LazyColumn(
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(chat.reversed()) { message ->
                when {
                    message.fromUser -> Column(Modifier.fillMaxWidth()) {
                        Text(
                            text = message.text,
                            color = palette.secondary,
                            fontSize = 15.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        message.screenApp?.let {
                            Text(
                                text = stringResource(R.string.chat_screen_from, it),
                                color = palette.faint,
                                fontSize = 12.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    message.action -> Row(verticalAlignment = Alignment.CenterVertically) {
                        val tint = if (message.error) palette.error else palette.accent
                        Icon(
                            (if (message.error) Glyph.ALERT else Glyph.CHECK).vector,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(message.text, color = tint, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                    else -> Text(
                        text = if (message.pending && message.text.isEmpty()) "…" else message.text,
                        color = if (message.error) palette.error else palette.fg,
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun Hint(text: String, bright: Boolean = false, glyph: Glyph? = null) {
    val palette = LocalPalette.current
    val color = if (bright) palette.fg else palette.secondary
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
        glyph?.let { Icon(it.vector, contentDescription = null, tint = color, modifier = Modifier.padding(end = 14.dp).size(20.dp)) }
        Text(text = text, color = color, fontSize = if (bright) 22.sp else 15.sp)
    }
}
