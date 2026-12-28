package com.gru.app.feature.tutor

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.ui.common.GruOutlinedButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private enum class Saved { NOTHING, OK, FAILED }

/** New, past, export and clear. */
@Composable
internal fun SessionMenu(
    state: AskState,
    viewModel: AskViewModel,
) {
    var listed by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable(state.conversationId) { mutableStateOf(Saved.NOTHING) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val create =
        rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
            if (uri != null) {
                scope.launch {
                    val text = viewModel.exportText() ?: return@launch
                    saved = if (write(context, uri, text)) Saved.OK else Saved.FAILED
                }
            }
        }
    val hasOne = state.conversationId != null
    // Only what can be used is offered, so that a first visit is not a row of dead buttons.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (hasOne) GruOutlinedButton(onClick = { viewModel.open(null) }) { Text(stringResource(R.string.ask_new)) }
        if (state.conversations.isNotEmpty()) {
            GruOutlinedButton(onClick = { listed = !listed }) { Text(stringResource(R.string.ask_past)) }
        }
        if (hasOne) {
            GruOutlinedButton(
                onClick = {
                    saved = Saved.NOTHING
                    try {
                        create.launch("conversation.txt")
                    } catch (_: ActivityNotFoundException) {
                        saved = Saved.FAILED
                    }
                },
                enabled = !state.running,
            ) { Text(stringResource(R.string.ask_export)) }
            GruOutlinedButton(onClick = { confirming = true }) { Text(stringResource(R.string.ask_clear)) }
        }
    }
    if (saved == Saved.OK) Text(stringResource(R.string.ask_exported))
    if (saved == Saved.FAILED) Text(stringResource(R.string.ask_export_failed))
    if (listed) {
        Column {
            state.conversations.forEach { conversation ->
                TextButton(
                    onClick = {
                        listed = false
                        viewModel.open(conversation.id)
                    },
                ) { Text(conversation.title) }
            }
        }
    }
    if (confirming) {
        ConfirmClear(
            onClear = {
                confirming = false
                viewModel.clear()
            },
            onKeep = { confirming = false },
        )
    }
}

@Composable
private fun ConfirmClear(
    onClear: () -> Unit,
    onKeep: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.ask_clear_title)) },
        text = { Text(stringResource(R.string.ask_clear_text)) },
        confirmButton = { TextButton(onClick = onClear) { Text(stringResource(R.string.ask_clear)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.ask_keep)) } },
    )
}

/** Writes to the place the student picked; the app itself keeps no copy. */
private suspend fun write(
    context: Context,
    uri: Uri,
    text: String,
): Boolean =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
