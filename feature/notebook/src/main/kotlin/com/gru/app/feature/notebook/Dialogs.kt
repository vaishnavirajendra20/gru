package com.gru.app.feature.notebook

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

@Composable
internal fun NameDialog(
    title: String,
    start: String,
    onName: (String) -> Unit,
    onClose: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.notes_name)) }, singleLine = true) },
        confirmButton = {
            TextButton(
                onClick = {
                    onName(name)
                    onClose()
                },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.notes_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.notes_cancel)) } },
    )
}

@Composable
internal fun ConfirmDelete(
    question: String,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        text = { Text(question) },
        confirmButton = {
            TextButton(onClick = {
                onDelete()
                onClose()
            }) { Text(stringResource(R.string.notes_delete)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.notes_cancel)) } },
    )
}
