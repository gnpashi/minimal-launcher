package com.minimal.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.minimal.launcher.R

@Composable
fun SettingsDialog(
    initialEndpoint: String,
    hasToken: Boolean,
    onSave: (endpoint: String, token: String?, clearToken: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var endpoint by remember { mutableStateOf(initialEndpoint) }
    var token by remember { mutableStateOf("") }
    var clearToken by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text(stringResource(R.string.settings_endpoint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    supportingText = if (endpoint.isNotBlank() && !endpoint.trim().startsWith("https://")) {
                        { Text(stringResource(R.string.settings_https_warning)) }
                    } else null,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; clearToken = false },
                    label = { Text(stringResource(R.string.settings_token)) },
                    placeholder = if (hasToken && !clearToken) {
                        { Text(stringResource(R.string.settings_token_saved)) }
                    } else null,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                )
                if (hasToken && !clearToken) {
                    TextButton(onClick = { clearToken = true; token = "" }) {
                        Text(stringResource(R.string.settings_clear_token))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(endpoint, token.ifBlank { null }, clearToken) }) {
                Text(stringResource(R.string.settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}
