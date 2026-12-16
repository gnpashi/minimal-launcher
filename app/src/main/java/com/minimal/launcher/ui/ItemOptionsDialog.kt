package com.minimal.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.minimal.launcher.R

/** Long-press menu: alias, hide / un-hide, app info. */
@Composable
fun ItemOptionsDialog(
    label: String,
    alias: String,
    hidden: Boolean,
    pinned: Boolean,
    hasInfo: Boolean,
    onSaveAlias: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleHidden: () -> Unit,
    onInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(alias) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(R.string.options_alias)) },
                    placeholder = { Text(stringResource(R.string.options_alias_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                )
                TextButton(onClick = onTogglePin) {
                    Text(stringResource(if (pinned) R.string.options_unpin else R.string.options_pin))
                }
                TextButton(onClick = onToggleHidden) {
                    Text(stringResource(if (hidden) R.string.options_unhide else R.string.options_hide))
                }
                if (hasInfo) {
                    TextButton(onClick = onInfo) { Text(stringResource(R.string.options_info)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSaveAlias(value) }) { Text(stringResource(R.string.settings_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}
