package com.gru.app.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gru.app.core.model.Folder
import com.gru.app.core.model.canMove
import com.gru.app.core.model.lineage
import com.gru.app.ui.common.Space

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
    state: BrowseState,
    browse: BrowseViewModel,
) {
    val folders = state.folders
    var renaming by rememberSaveable(folder.id) { mutableStateOf(false) }
    var removing by rememberSaveable(folder.id) { mutableStateOf(false) }
    var more by rememberSaveable(folder.id) { mutableStateOf(false) }
    val inside = state.filings.values.count { it.folderId == folder.id && !it.archived }
    Card(
        onClick = { browse.change { it.copy(folderId = folder.id, search = "") } },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Text(folder.name, style = MaterialTheme.typography.headlineSmall)
            Text(pluralStringResource(R.plurals.library_folder_files, inside, inside))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                MoreButton(more) { more = !more }
                if (more) {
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

/** Shows or hides what is used less often. */
@Composable
internal fun MoreButton(
    open: Boolean,
    onToggle: () -> Unit,
) {
    TextButton(onClick = onToggle) { Text(stringResource(if (open) R.string.library_less else R.string.library_more)) }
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
