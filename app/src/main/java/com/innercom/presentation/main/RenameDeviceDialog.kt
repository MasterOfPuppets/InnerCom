package com.innercom.presentation.main

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.innercom.R
import com.innercom.core.domain.identity.DeviceNameError

data class NameActions(
    val onRenameClick: () -> Unit = {},
    val onNameTextChange: (String) -> Unit = {},
    val onRandomNameClick: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

@Composable
fun RenameDeviceDialog(editor: NameEditorState, actions: NameActions) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(R.string.device_name_dialog_title)) },
        text = { NameField(editor, actions.onNameTextChange) },
        confirmButton = {
            TextButton(onClick = actions.onConfirm) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = actions.onRandomNameClick) {
                    Text(stringResource(R.string.device_name_random))
                }
                TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

@Composable
private fun NameField(editor: NameEditorState, onTextChange: (String) -> Unit) {
    OutlinedTextField(
        value = editor.text,
        onValueChange = onTextChange,
        singleLine = true,
        isError = editor.error != null,
        supportingText = editor.error?.let { error -> { Text(stringResource(messageFor(error))) } },
    )
}

@StringRes
private fun messageFor(error: DeviceNameError): Int = when (error) {
    DeviceNameError.EMPTY -> R.string.device_name_error_empty
    DeviceNameError.TOO_LONG -> R.string.device_name_error_too_long
}
