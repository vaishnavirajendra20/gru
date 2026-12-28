package com.gru.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.MemoryCategory
import com.gru.app.core.model.MemoryRecord
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard
import com.gru.app.ui.common.readableWidth

@Composable
fun MemoryScreen(
    onBack: () -> Unit,
    model: MemoryViewModel = hiltViewModel(),
) {
    val records by model.records.collectAsStateWithLifecycle()
    val files by model.files.collectAsStateWithLifecycle()
    val saved by model.saved.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Document?>(null) }
    // What a tap would delete, held until it is agreed to.
    var confirming by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) model.export(uri)
        }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.safeDrawingPadding().padding(horizontal = Space.medium).readableWidth(),
            contentPadding = PaddingValues(vertical = Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            item {
                ScreenHeader(
                    stringResource(R.string.memory_title),
                    stringResource(R.string.memory_back),
                    onBack,
                    stringResource(if (records.isEmpty()) R.string.memory_empty else R.string.memory_note),
                )
            }
            items(records, key = { it.id }) { record -> Remembered(record, model::edit, model::delete) }
            if (records.isNotEmpty()) {
                item {
                    TextButton(onClick = { export.launch("gru-memory.json") }) { Text(stringResource(R.string.memory_export)) }
                    if (saved) Text(stringResource(R.string.memory_exported))
                    DeleteAll { confirming = it to model::deleteAll }
                }
            }
            item {
                StudyCard(stringResource(R.string.memory_stays_title), quiet = true) {
                    Text(stringResource(R.string.memory_stays))
                }
            }
            item {
                Section(R.string.memory_files_title)
                val note = stringResource(R.string.memory_confirm_general)
                TextButton(onClick = { confirming = note to { model.clearChats(null) } }) {
                    Text(stringResource(R.string.memory_clear_general))
                }
            }
            items(files, key = { "file-" + it.id }) { file ->
                val note = stringResource(R.string.memory_confirm_file, file.title)
                File(file, { confirming = note to { model.clearChats(file.id) } }) { removing = file }
            }
        }
    }
    confirming?.let { (note, delete) -> Confirm(note, delete) { confirming = null } }
    removing?.let { file -> RemoveFile(file, { model.removeFile(file.id) }) { removing = null } }
}

@Composable
private fun RemoveFile(
    file: Document,
    onRemove: () -> Unit,
    onDone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.memory_remove_title, file.title)) },
        text = { Text(stringResource(R.string.memory_remove_note)) },
        confirmButton = {
            TextButton(onClick = {
                onRemove()
                onDone()
            }) { Text(stringResource(R.string.memory_remove)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.backup_cancel)) } },
    )
}

@Composable
private fun Confirm(
    note: String,
    onDelete: () -> Unit,
    onDone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.memory_confirm_title)) },
        text = { Text(note) },
        confirmButton = {
            TextButton(onClick = {
                onDelete()
                onDone()
            }) { Text(stringResource(R.string.memory_delete)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.backup_cancel)) } },
    )
}

@Composable
private fun DeleteAll(onAsk: (note: String) -> Unit) {
    val note = stringResource(R.string.memory_confirm_all)
    TextButton(onClick = { onAsk(note) }) { Text(stringResource(R.string.memory_delete_all)) }
}

@Composable
private fun Section(title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

/** One thing that is kept, with what can be done about it. */
@Composable
private fun Entry(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(Space.medium), content = content)
    }
}

@Composable
private fun File(
    file: Document,
    onClearChats: () -> Unit,
    onRemove: () -> Unit,
) {
    val state =
        when (file.state) {
            DocumentState.READY -> R.string.memory_file_ready
            DocumentState.IMPORTING -> R.string.memory_file_importing
            DocumentState.FAILED -> R.string.memory_file_failed
        }
    Entry {
        Text(file.title, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(state), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onClearChats) { Text(stringResource(R.string.memory_clear_chats)) }
            TextButton(onClick = onRemove) { Text(stringResource(R.string.memory_remove_file)) }
        }
    }
}

@Composable
private fun Remembered(
    record: MemoryRecord,
    onEdit: (MemoryRecord, String) -> Unit,
    onDelete: (MemoryRecord) -> Unit,
) {
    var value by remember(record) { mutableStateOf(record.about.value) }
    val kind =
        when (record.about.category) {
            MemoryCategory.PREFERENCE -> R.string.memory_preference
            MemoryCategory.GOAL -> R.string.memory_goal
            MemoryCategory.MISTAKE -> R.string.memory_mistake
        }
    Entry {
        // Preferences are chosen from what the rules understand, so only free text can be rewritten.
        if (record.about.category == MemoryCategory.GOAL) {
            OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(kind)) })
        } else {
            Text(stringResource(kind), style = MaterialTheme.typography.labelMedium)
            Text(record.about.value, style = MaterialTheme.typography.titleMedium)
        }
        Text(record.about.source, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (value != record.about.value) {
                TextButton(onClick = { onEdit(record, value) }) { Text(stringResource(R.string.memory_save)) }
            }
            TextButton(onClick = { onDelete(record) }) { Text(stringResource(R.string.memory_delete)) }
        }
    }
}
