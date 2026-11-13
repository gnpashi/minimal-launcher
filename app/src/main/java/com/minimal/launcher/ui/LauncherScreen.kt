package com.minimal.launcher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimal.launcher.ChatMessage
import com.minimal.launcher.LauncherViewModel
import com.minimal.launcher.R
import com.minimal.launcher.results.QuickAction
import com.minimal.launcher.results.ResultItem
import com.minimal.launcher.query.Query
import com.minimal.launcher.query.QueryParser
import com.minimal.launcher.query.TimerParser
import com.minimal.launcher.search.Completion

@Composable
fun LauncherScreen(vm: LauncherViewModel) {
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

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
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
            .padding(horizontal = 16.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
            when (parsed) {
                is Query.Agent -> ChatPanel(vm.chat)
                is Query.Timer -> Hint(stringResource(R.string.timer_preview, TimerParser.describe(parsed.seconds)), bright = true)
                Query.Settings -> Hint(stringResource(R.string.settings_preview), bright = true)
                Query.Empty -> Column(Modifier.fillMaxSize()) {
                    Clock(vm.resumeTick, onClockClick = vm::openClock, onDateClick = vm::openCalendar)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                        if (results.isEmpty()) Hint(stringResource(R.string.empty_hint)) else
                            ResultList(results, highlightFirst = false, badge, onOpen = vm::open, onLongPress = vm::onLongPress, onQuick = vm::runQuickAction)
                    }
                }
                Query.Hidden -> if (results.isEmpty()) Hint(stringResource(R.string.hidden_empty)) else
                    ResultList(results, highlightFirst = false, badge, onOpen = vm::open, onLongPress = vm::onLongPress, onQuick = vm::runQuickAction)
                is Query.Apps, is Query.Action ->
                    ResultList(results, highlightFirst = true, badge, onOpen = vm::open, onLongPress = vm::onLongPress, onQuick = vm::runQuickAction)
            }
        }
        vm.screenAttachment?.takeIf { parsed is Query.Agent }?.let { screen ->
            Text(
                text = stringResource(R.string.screen_attached, screen.appLabel),
                color = Accent,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(onClick = vm::dropScreen)
                    .padding(top = 6.dp),
            )
        }
        SearchBar(
            value = query,
            completion = completion,
            onValueChange = vm::onQueryChange,
            onSubmit = vm::submit,
            busy = vm.agentBusy,
            resumeTick = vm.resumeTick,
        )
    }

    if (vm.showSettings) {
        SettingsDialog(
            initialEndpoint = vm.agentSettings.endpoint,
            hasToken = vm.agentSettings.hasToken,
            onSave = vm::saveSettings,
            onDismiss = vm::closeSettings,
        )
    }

    vm.optionsFor?.let { item ->
        ItemOptionsDialog(
            label = item.label,
            alias = vm.aliasOf(item),
            hidden = vm.isHidden(item),
            hasInfo = item.hasInfo,
            onSaveAlias = { vm.saveAlias(item, it) },
            onToggleHidden = { vm.toggleHidden(item) },
            onInfo = { vm.openInfo(item) },
            onDismiss = vm::closeOptions,
        )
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
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(resumeTick) {
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }

    // TextFieldValue so text set from outside (autocomplete, clearing) puts the cursor at the end.
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))

    val ghost = Completion.ghost(value, completion)
    val accept = { completion?.let(onValueChange) }

    Column(Modifier.padding(bottom = 8.dp)) {
        HorizontalDivider(color = Dim.copy(alpha = 0.3f))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    if (it.text != value) onValueChange(it.text)
                },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 24.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = GhostTransformation(ghost),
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
                            accept()
                            true
                        } else false
                    },
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text(stringResource(R.string.search_hint), color = Dim, fontSize = 24.sp)
                        inner()
                    }
                },
            )
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Dim, strokeWidth = 2.dp)
        }
    }
}

/** Draws [ghost] in grey after the typed text; the cursor and editing only ever touch the real text. */
private class GhostTransformation(private val ghost: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ghost.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val shown = buildAnnotatedString {
            append(text)
            withStyle(SpanStyle(color = Dim)) { append(ghost) }
        }
        val length = text.length
        return TransformedText(shown, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(length)
        })
    }

    override fun equals(other: Any?) = other is GhostTransformation && other.ghost == ghost
    override fun hashCode() = ghost.hashCode()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ResultList(
    items: List<ResultItem>,
    highlightFirst: Boolean,
    badge: (ResultItem) -> Int,
    onOpen: (ResultItem) -> Unit,
    onLongPress: (ResultItem) -> Unit,
    onQuick: (ResultItem, QuickAction) -> Unit,
) {
    // Best match sits right above the search bar, closest to the thumb.
    LazyColumn(reverseLayout = true, modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            val top = highlightFirst && index == 0
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onOpen(item) }, onLongClick = { onLongPress(item) })
                    .padding(vertical = 10.dp),
            ) {
                Text(
                    text = item.label,
                    color = if (top) Color.White else Color.White.copy(alpha = 0.8f),
                    fontSize = 22.sp,
                    fontWeight = if (top) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                badge(item).takeIf { it > 0 }?.let { count ->
                    Text(
                        text = "● $count",
                        color = Accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 10.dp, bottom = 3.dp),
                    )
                }
                item.subtitle?.let {
                    Text(
                        text = it,
                        color = Dim,
                        fontSize = 14.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 10.dp, bottom = 3.dp),
                    )
                }
                if (item.quickActions.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    item.quickActions.forEach { action ->
                        Text(
                            text = action.icon,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .clickable { onQuick(item, action) }
                                .padding(horizontal = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatPanel(chat: List<ChatMessage>, emptyHint: String = stringResource(R.string.agent_hint)) {
    if (chat.isEmpty()) {
        Hint(emptyHint)
        return
    }
    SelectionContainer {
        LazyColumn(
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(chat.reversed()) { message ->
                val color = when {
                    message.error -> Color(0xFFFF8A80)
                    message.action -> Color(0xFF9FE2BF)
                    message.fromUser -> Dim
                    else -> Color.White
                }
                Text(
                    text = when {
                        message.fromUser -> "› ${message.text}" + (message.screenApp?.let { "  📄 $it" } ?: "")
                        message.pending && message.text.isEmpty() -> "…"
                        else -> message.text
                    },
                    color = color,
                    fontSize = if (message.fromUser || message.action) 16.sp else 18.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Hint(text: String, bright: Boolean = false) {
    Text(
        text = text,
        color = if (bright) Color.White else Dim,
        fontSize = if (bright) 22.sp else 16.sp,
        modifier = Modifier.padding(vertical = 10.dp),
    )
}
