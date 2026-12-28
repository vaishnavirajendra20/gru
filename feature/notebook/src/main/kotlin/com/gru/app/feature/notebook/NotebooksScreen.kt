package com.gru.app.feature.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.Folder
import com.gru.app.core.model.NoteHit
import com.gru.app.core.model.Notebook
import com.gru.app.core.model.lineage
import com.gru.app.ui.common.Space

private enum class Naming { NOTEBOOK, FOLDER }

/** Plan Part 4.6: the notebooks, by folder, with a search through everything written in them. */
@Composable
fun NotebooksScreen(
    onBack: (() -> Unit)?,
    onOpen: (notebookId: String, pageId: String?) -> Unit,
    viewModel: NotebooksViewModel = hiltViewModel(),
) {
    val shelf by viewModel.shelf.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val hits by viewModel.hits.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf<Naming?>(null) }
    var shelfFor by rememberSaveable { mutableStateOf<String?>(null) }
    val newNotebook = { folderId: String? ->
        shelfFor = folderId
        naming = Naming.NOTEBOOK
    }
    val width = bookWidth()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.safeDrawingPadding().padding(horizontal = Space.medium)) {
            val perRow = (maxWidth / (width + Space.small)).toInt().coerceAtLeast(1)
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Space.medium),
                contentPadding = PaddingValues(vertical = Space.medium),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                        onBack?.let { TextButton(onClick = it) { Text(stringResource(R.string.notes_back)) } }
                        Text(
                            stringResource(R.string.notes_title),
                            Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        OutlinedTextField(
                            query,
                            viewModel::search,
                            Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.notes_search)) },
                            singleLine = true,
                        )
                    }
                }
                if (query.isNotBlank()) {
                    if (hits.isEmpty()) item { Text(stringResource(R.string.notes_nothing_found)) }
                    items(hits) { hit -> Hit(hit) { onOpen(hit.notebookId, hit.pageId) } }
                } else {
                    item {
                        Folders(shelf, viewModel::show) {
                            if (it == Naming.NOTEBOOK) newNotebook(shelf.folderId) else naming = it
                        }
                    }
                    if (shelf.notebooks?.isEmpty() == true) item { Text(stringResource(R.string.notes_empty)) }
                    shelves(shelf, perRow, viewModel, { onOpen(it, null) }, newNotebook)
                }
            }
        }
    }
    when (naming) {
        Naming.NOTEBOOK -> {
            NameDialog(stringResource(R.string.notes_new), "", { viewModel.create(it, shelfFor) }) { naming = null }
        }

        Naming.FOLDER -> {
            NameDialog(stringResource(R.string.notes_new_folder), "", viewModel::newFolder) { naming = null }
        }

        null -> {}
    }
}

@Composable
private fun Hit(
    hit: NoteHit,
    onOpen: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.notes_hit, hit.notebookName, hit.position + 1), style = MaterialTheme.typography.titleSmall)
            if (hit.pageTitle.isNotBlank()) Text(hit.pageTitle)
            if (hit.words.isNotEmpty()) Text(hit.words, maxLines = 3)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Folders(
    shelf: Shelf,
    onShow: (String?) -> Unit,
    onNew: (Naming) -> Unit,
) {
    Column {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onNew(Naming.NOTEBOOK) }) { Text(stringResource(R.string.notes_new)) }
            OutlinedButton(onClick = { onNew(Naming.FOLDER) }) { Text(stringResource(R.string.notes_new_folder)) }
        }
        if (shelf.folders.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(shelf.folderId == null, { onShow(null) }, { Text(stringResource(R.string.notes_all_folders)) })
                shelf.folders.forEach { folder ->
                    FilterChip(shelf.folderId == folder.id, { onShow(folder.id) }, { Text(folder.name) })
                }
            }
        }
    }
}

/** The shelves, cut into rows as wide as the screen allows, each row on its own board. */
private fun LazyListScope.shelves(
    shelf: Shelf,
    perRow: Int,
    viewModel: NotebooksViewModel,
    onOpen: (String) -> Unit,
    onNew: (String?) -> Unit,
) {
    val notebooks = shelf.notebooks ?: return
    shelvesOf(notebooks, shelf.folders, shelf.folderId).forEach { row ->
        if (shelf.folders.isNotEmpty()) {
            item(key = "shelf-${row.folderId}") { ShelfName(shelf.folders, row.folderId) }
        }
        // The last place of the last row is the empty one.
        val places: List<Notebook?> = row.notebooks + null
        places.chunked(perRow).forEachIndexed { index, line ->
            item(key = "row-${row.folderId}-$index") {
                Plank {
                    line.forEach { notebook ->
                        key(notebook?.id) {
                            if (notebook == null) {
                                EmptySlot { onNew(row.folderId) }
                            } else {
                                Book(notebook, shelf.folders, viewModel) { onOpen(notebook.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfName(
    folders: List<Folder>,
    folderId: String?,
) {
    val name =
        folders
            .lineage(folderId)
            .reversed()
            .joinToString(" / ") { it.name }
            .ifEmpty { stringResource(R.string.notes_top) }
    Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}
