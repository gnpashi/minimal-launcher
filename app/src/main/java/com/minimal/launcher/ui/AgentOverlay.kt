package com.minimal.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimal.launcher.LauncherViewModel
import com.minimal.launcher.R
import com.minimal.launcher.settings.UiSettings

/** Chat panel floating over whatever app is open; the app stays visible behind it. Tap outside to close. */
@Composable
fun AgentOverlay(vm: LauncherViewModel, onClose: () -> Unit) {
    val palette = LocalPalette.current
    val prefs by UiSettings.state.collectAsState()
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var shown by remember { mutableStateOf(!prefs.animations) }
    LaunchedEffect(Unit) {
        shown = true
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    Haptics(vm.hapticTick, prefs.haptics)

    Box(
        Modifier
            .fillMaxSize()
            .background(palette.scrim.copy(alpha = prefs.dim * 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .imePadding(),
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    // Swallow taps on the panel so they don't close it.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .background(palette.scrim.copy(alpha = 0.82f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = Gutter, vertical = 16.dp),
            ) {
                Box(Modifier.heightIn(max = 380.dp).fillMaxWidth()) {
                    ChatPanel(vm.chat, emptyHint = stringResource(R.string.overlay_hint))
                }
                vm.screenAttachment?.let { screen ->
                    AttachmentLine(stringResource(R.string.screen_attached, screen.appLabel), onClick = vm::dropScreen)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.fg, fontSize = 19.sp, fontFamily = LocalAppFont.current),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            vm.askAgent(text)
                            text = ""
                        }),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        decorationBox = { inner ->
                            Box {
                                if (text.isEmpty()) Text(stringResource(R.string.overlay_input_hint), color = palette.faint, fontSize = 19.sp)
                                inner()
                            }
                        },
                    )
                    if (vm.agentBusy) CircularProgressIndicator(Modifier.size(16.dp), color = palette.accent, strokeWidth = 1.5.dp)
                }
            }
        }
    }
}
