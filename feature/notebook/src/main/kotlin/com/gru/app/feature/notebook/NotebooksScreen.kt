package com.gru.app.feature.notebook

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.NoteHit
import com.gru.app.core.model.Notebook
import kotlinx.coroutines.launch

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
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                item { Folders(shelf, viewModel::show) { naming = it } }
                val notebooks = shelf.notebooks
                if (notebooks != null && notebooks.isEmpty()) item { Text(stringResource(R.string.notes_empty)) }
                items(notebooks.orEmpty(), key = { it.id }) { NotebookCard(it, shelf, viewModel) { onOpen(it.id, null) } }
            }
        }
    }
    when (naming) {
        Naming.NOTEBOOK -> {
            NameDialog(stringResource(R.string.notes_new), "", viewModel::create) { naming = null }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotebookCard(
    notebook: Notebook,
    shelf: Shelf,
    viewModel: NotebooksViewModel,
    onOpen: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Text(notebook.name, style = MaterialTheme.typography.titleMedium)
            FlowRow {
                MoveTo(notebook, shelf, viewModel::change)
                TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.notes_rename)) }
                Export(notebook, viewModel.exports, pdf = true)
                Export(notebook, viewModel.exports, pdf = false)
                TextButton(onClick = { deleting = true }) { Text(stringResource(R.string.notes_delete)) }
            }
        }
    }
    if (renaming) {
        NameDialog(stringResource(R.string.notes_rename), notebook.name, { viewModel.change(notebook.copy(name = it)) }) {
            renaming = false
        }
    }
    if (deleting) {
        ConfirmDelete(stringResource(R.string.notes_delete_notebook, notebook.name), { viewModel.delete(notebook) }) { deleting = false }
    }
}

@Composable
private fun MoveTo(
    notebook: Notebook,
    shelf: Shelf,
    onChange: (Notebook) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val none = stringResource(R.string.notes_top)
    val name = shelf.folders.firstOrNull { it.id == notebook.folderId }?.name ?: none
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.notes_in_folder, name)) }
        DropdownMenu(open, { open = false }) {
            (listOf(null to none) + shelf.folders.map { it.id to it.name }).forEach { (id, label) ->
                DropdownMenuItem({ Text(label) }, {
                    open = false
                    onChange(notebook.copy(folderId = id))
                })
            }
        }
    }
}

@Composable
private fun Export(
    notebook: Notebook,
    exports: NotebookExports,
    pdf: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val type = if (pdf) "application/pdf" else "application/zip"
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(type)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val done = exports.write(notebook, uri, pdf)
                val message = if (done) R.string.notes_exported else R.string.notes_export_failed
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    TextButton(onClick = { launcher.launch(notebook.name + if (pdf) ".pdf" else ".zip") }) {
        Text(stringResource(if (pdf) R.string.notes_export_pdf else R.string.notes_export_data))
    }
}
