package com.gru.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Document
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Footprint

/** Where a document is filed and whether questions may use it. */
@Composable
internal fun OrganiseDialog(
    title: String,
    filing: Filing,
    folders: List<Folder>,
    onClose: () -> Unit,
    onSave: (Filing) -> Unit,
) {
    var folder by rememberSaveable { mutableStateOf(filing.folderId) }
    var subject by rememberSaveable { mutableStateOf(filing.subject) }
    var tags by rememberSaveable { mutableStateOf(filing.tags.joinToString(", ")) }
    var used by rememberSaveable { mutableStateOf(!filing.excluded) }
    var archived by rememberSaveable { mutableStateOf(filing.archived) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(
                modifier =
                    androidx.compose.ui.Modifier
                        .verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(8.dp),
            ) {
                Choice(stringResource(R.string.library_in_folder), folder, listOf(null) + folders.map { it.id }, {
                    folderName(folders, it)
                }) { folder = it }
                OutlinedTextField(subject, { subject = it }, label = { Text(stringResource(R.string.library_subject)) }, singleLine = true)
                OutlinedTextField(tags, { tags = it }, label = { Text(stringResource(R.string.library_tags)) })
                Toggle(stringResource(R.string.library_in_questions), used) { used = it }
                Toggle(stringResource(R.string.library_archive), archived) { archived = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onClose()
                    onSave(Filing(filing.documentId, folder, subject, archived, !used, tags.split(',').toSet()))
                },
            ) { Text(stringResource(R.string.library_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.library_cancel)) } },
    )
}

@Composable
private fun Toggle(
    label: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Switch(on, onChange)
        Text(label)
    }
}

/** Says what goes with a document before it is removed (docs/data/DELETION.md). */
@Composable
internal fun RemoveDialog(
    document: Document,
    footprint: suspend () -> Footprint,
    onClose: () -> Unit,
    onRemove: () -> Unit,
) {
    val counts by produceState<Footprint?>(null, document.id) { value = footprint() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.library_remove)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.library_remove_warning, document.title))
                counts?.let { Text(stringResource(R.string.library_remove_counts, it.pages, it.passages, it.vectors)) }
                Text(stringResource(R.string.library_remove_kept))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onClose()
                    onRemove()
                },
                enabled = counts != null,
            ) { Text(stringResource(R.string.library_remove)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.library_keep)) } },
    )
}
