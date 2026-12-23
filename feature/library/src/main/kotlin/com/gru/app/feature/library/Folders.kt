package com.gru.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Folder
import com.gru.app.core.model.canMove
import com.gru.app.core.model.lineage

/** "Science / Physics", or what stands for no folder. */
@Composable
internal fun folderName(
    folders: List<Folder>,
    id: String?,
): String =
    folders
        .lineage(id)
        .reversed()
        .joinToString(" / ") { it.name }
        .ifEmpty { stringResource(R.string.library_top) }

@Composable
internal fun FolderCard(
    folder: Folder,
    folders: List<Folder>,
    browse: BrowseViewModel,
) {
    var renaming by rememberSaveable(folder.id) { mutableStateOf(false) }
    var removing by rememberSaveable(folder.id) { mutableStateOf(false) }
    OutlinedCard(onClick = { browse.change { it.copy(folderId = folder.id, search = "") } }, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.library_folder, folder.name), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.library_rename)) }
                val targets = (listOf(null) + folders.map { it.id }).filter { folders.canMove(folder.id, it) }
                Choice(stringResource(R.string.library_in_folder), folder.parentId, targets, { folderName(folders, it) }) {
                    browse.save(folder.copy(parentId = it))
                }
                FilterChip(
                    !folder.excluded,
                    { browse.save(folder.copy(excluded = !folder.excluded)) },
                    { Text(stringResource(R.string.library_in_questions)) },
                )
                TextButton(onClick = { removing = true }) { Text(stringResource(R.string.library_remove)) }
            }
        }
    }
    if (renaming) {
        NameDialog(stringResource(R.string.library_rename), folder.name, { renaming = false }) { browse.save(folder.copy(name = it)) }
    }
    if (removing) {
        AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text(stringResource(R.string.library_remove)) },
            text = { Text(stringResource(R.string.library_remove_folder, folder.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        removing = false
                        browse.removeFolder(folder.id)
                    },
                ) { Text(stringResource(R.string.library_remove)) }
            },
            dismissButton = { TextButton(onClick = { removing = false }) { Text(stringResource(R.string.library_keep)) } },
        )
    }
}

@Composable
internal fun NameDialog(
    title: String,
    start: String,
    onClose: () -> Unit,
    onName: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true) },
        confirmButton = {
            TextButton(
                onClick = {
                    onClose()
                    onName(name)
                },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.library_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.library_cancel)) } },
    )
}
