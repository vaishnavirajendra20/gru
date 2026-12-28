package com.gru.app.feature.library

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.ingestion.ImportNotice
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.MATCH_END
import com.gru.app.core.model.MATCH_START
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.IndexStatus
import com.gru.app.ui.common.Space
import java.io.File

private val COLUMN = 320.dp

/** The library: import files, a folder or scanned pages, follow each import, and open, replace or remove. */
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onFind: (String, String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
    scanner: ScanViewModel = hiltViewModel(),
    browse: BrowseViewModel = hiltViewModel(),
    books: RecentViewModel = hiltViewModel(),
) {
    val scan by scanner.state.collectAsStateWithLifecycle()
    var cameraMissing by rememberSaveable { mutableStateOf(false) }
    val photograph = rememberCamera(scanner::photographed) { cameraMissing = true }
    if (scan.open) {
        ScanScreen(scan, scanner, photograph)
        return
    }
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val folderCut by viewModel.cut.collectAsStateWithLifecycle()
    val index by viewModel.index.collectAsStateWithLifecycle()
    val state by browse.state.collectAsStateWithLifecycle()
    val exported by browse.export.collectAsStateWithLifecycle()
    val add = rememberPickers(viewModel, documents)
    val export = rememberExporter(browse)
    var naming by rememberSaveable { mutableStateOf(false) }
    val open = state.browse.folderId
    BackHandler(enabled = open != null) {
        browse.change { it.copy(folderId = state.folders.firstOrNull { folder -> folder.id == open }?.parentId) }
    }
    val recent by books.recent.collectAsStateWithLifecycle()
    // Only on the first view: inside a folder or a search the student is looking for something else.
    val atStart = open == null && !state.browse.query.anyFolder
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(COLUMN),
            modifier = Modifier.safeDrawingPadding().padding(horizontal = Space.large).testTag("library"),
            contentPadding = PaddingValues(vertical = Space.large),
            horizontalArrangement = Arrangement.spacedBy(Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            wide { Heading(onBack, add, photograph) { Notices(cameraMissing, notice, folderCut) } }
            // Above the search and filters, which would push it half way down a phone.
            if (atStart && recent.isNotEmpty()) wide { RecentShelf(recent, books::cover, onOpen) }
            wide {
                Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    Tools(state, browse, { naming = true }, documents.isNotEmpty(), { export(null) })
                    ExportNotice(exported)
                    IndexNotice(index)
                    if (open != null) FolderTrail(state, browse)
                    if (documents.isEmpty()) Text(stringResource(R.string.library_empty))
                }
            }
            folderItems(state, browse)
            hitItems(state) { hit -> viewModel.openAt(hit) { onFind(it, state.browse.search) } }
            documentItems(state, jobs, browse, books) { actionsFor(it, viewModel, onOpen, add, export) }
        }
    }
    if (naming) NameDialog(stringResource(R.string.library_new_folder), "", { naming = false }, browse::newFolder)
}

/** The files, and the reading of more once the end of them is reached. */
private fun LazyGridScope.documentItems(
    state: BrowseState,
    jobs: Map<String, ImportJob>,
    browse: BrowseViewModel,
    books: RecentViewModel,
    actions: (String) -> DocumentActions,
) {
    items(state.documents, key = { it.id }) { document ->
        DocumentCard(document, jobs[document.id], actions(document.id), state, browse, books::cover)
    }
    // Reaching the end of a full page reads the next one.
    if (state.documents.size >= state.browse.limit) {
        item(key = "more") { LaunchedEffect(state.browse.limit) { browse.more() } }
    }
}

private fun LazyGridScope.hitItems(
    state: BrowseState,
    onOpen: (SearchHit) -> Unit,
) = items(state.hits, span = { GridItemSpan(maxLineSpan) }) { HitCard(it) { onOpen(it) } }

/** Something that takes a whole line of the grid. */
private fun LazyGridScope.wide(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

/** The folders of the open folder or, in a search, those whose name matches. */
private fun LazyGridScope.folderItems(
    state: BrowseState,
    browse: BrowseViewModel,
) {
    val search = state.browse.search.trim()
    val shown =
        when {
            !state.browse.query.anyFolder -> state.folders.filter { it.parentId == state.browse.folderId }
            search.isNotEmpty() -> state.folders.filter { it.name.contains(search, ignoreCase = true) }
            else -> emptyList()
        }
    items(shown, key = { "folder-${it.id}" }) { FolderCard(it, state, browse) }
    val nothing = shown.isEmpty() && state.documents.isEmpty() && state.hits.isEmpty()
    if (search.isNotEmpty() && nothing) {
        wide { Text(stringResource(R.string.library_no_hits)) }
    }
}

/** Search, sort, filters and what can be done with the library as a whole. */
@Composable
private fun Tools(
    state: BrowseState,
    browse: BrowseViewModel,
    onNewFolder: () -> Unit,
    canExport: Boolean,
    onExportAll: () -> Unit,
) {
    // The box holds its own text: state that comes back through the database is too late to type into.
    var typed by rememberSaveable(state.browse.folderId) { mutableStateOf(state.browse.search) }
    SearchBox(typed) { text ->
        typed = text
        browse.change { it.copy(search = text) }
    }
    Filters(state) { filters -> browse.change { it.copy(filters = filters) } }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = onNewFolder) { Text(stringResource(R.string.library_new_folder)) }
        if (canExport) OutlinedButton(onClick = onExportAll) { Text(stringResource(R.string.library_export_all)) }
    }
}

@Composable
private fun FolderTrail(
    state: BrowseState,
    browse: BrowseViewModel,
) {
    val open = state.browse.folderId
    TextButton(
        onClick = { browse.change { it.copy(folderId = state.folders.firstOrNull { folder -> folder.id == open }?.parentId) } },
    ) { Text(stringResource(R.string.library_up, folderName(state.folders, open))) }
}

/** Asks the system where to put the zip file, then writes one document or, for null, all of them. */
@Composable
private fun rememberExporter(browse: BrowseViewModel): (String?) -> Unit {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val name = stringResource(R.string.library_export_name)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { target ->
            if (target != null) browse.export(target, chosen?.let(::setOf))
        }
    return {
        chosen = it
        picker.launch(name)
    }
}

@Composable
private fun ExportNotice(result: ExportResult) {
    when (result) {
        ExportResult.NONE -> Unit
        ExportResult.DONE -> Text(stringResource(R.string.library_exported))
        ExportResult.FAILED -> Text(stringResource(R.string.library_export_failed), color = MaterialTheme.colorScheme.error)
    }
}

/** Opens the system camera and hands over the photo it wrote. */
@Composable
private fun rememberCamera(
    onPhoto: (File) -> Unit,
    onMissing: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val photo = File(context.cacheDir, "scans/photo.jpg")
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            if (taken) onPhoto(photo)
        }
    return {
        photo.parentFile?.mkdirs()
        try {
            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", photo))
        } catch (ignored: ActivityNotFoundException) {
            onMissing()
        }
    }
}

internal class Pickers(
    val files: () -> Unit,
    val folder: () -> Unit,
    val replace: (String) -> Unit,
)

@Composable
private fun rememberPickers(
    viewModel: LibraryViewModel,
    documents: List<Document>,
): Pickers {
    val untitled = stringResource(R.string.library_untitled)
    var replacing by rememberSaveable { mutableStateOf<String?>(null) }
    val files =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) viewModel.import(uris, untitled)
        }
    val folder =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            if (tree != null) viewModel.importFolder(tree)
        }
    val newer =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val id = replacing
            if (uri != null && id != null && documents.any { it.id == id }) viewModel.replace(id, uri, untitled)
        }
    return Pickers(
        files = { files.launch(PICKABLE) },
        folder = { folder.launch(null) },
        replace = {
            replacing = it
            newer.launch(PICKABLE)
        },
    )
}

/** The name of the screen and the ways to add a file. */
@Composable
private fun Heading(
    onBack: () -> Unit,
    add: Pickers,
    onScan: () -> Unit,
    notices: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.library_back)) }
        Text(
            stringResource(R.string.library_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        AddButtons(add, onScan)
        notices()
    }
}

/** What went wrong or was left out while adding. */
@Composable
private fun Notices(
    cameraMissing: Boolean,
    notice: ImportNotice?,
    folderCut: Boolean,
) {
    if (cameraMissing) NoCamera()
    notice?.let { Notice(it) }
    FolderCut(folderCut)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddButtons(
    add: Pickers,
    onScan: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = add.files) { Text(stringResource(R.string.library_import)) }
        OutlinedButton(onClick = add.folder) { Text(stringResource(R.string.library_import_folder)) }
        OutlinedButton(onClick = onScan) { Text(stringResource(R.string.library_scan)) }
    }
}

@Composable
private fun SearchBox(
    query: String,
    onSearch: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onSearch,
        label = { Text(stringResource(R.string.library_search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun IndexNotice(index: IndexStatus) {
    val text =
        when (index) {
            is IndexStatus.Working -> {
                stringResource(R.string.library_index_working, index.done, index.total)
            }

            is IndexStatus.Paused -> {
                stringResource(R.string.library_index_paused, index.done, index.total)
            }

            is IndexStatus.Unavailable -> {
                if (index.reason == AppError.ModelMissing) {
                    stringResource(R.string.library_index_missing)
                } else {
                    stringResource(R.string.library_index_failed)
                }
            }

            IndexStatus.Ready, IndexStatus.Unknown -> {
                return
            }
        }
    Text(text, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun HitCard(
    hit: SearchHit,
    onOpen: () -> Unit,
) {
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.library_hit_place, hit.documentTitle, hit.chunk.page),
                style = MaterialTheme.typography.labelLarge,
            )
            hit.chunk.heading?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            Text(marked(hit.snippet))
        }
    }
}

/** Bolds the words between the match markers and drops the markers. */
private fun marked(snippet: String): AnnotatedString =
    buildAnnotatedString {
        for (c in snippet) {
            when (c) {
                MATCH_START -> pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                MATCH_END -> pop()
                '\n' -> append(' ')
                else -> append(c)
            }
        }
    }

@Composable
private fun Notice(notice: ImportNotice) {
    val text =
        when (notice) {
            ImportNotice.Duplicate -> R.string.library_duplicate
            ImportNotice.Unchanged -> R.string.library_unchanged
            is ImportNotice.Failed -> messageFor(notice.error)
        }
    Text(stringResource(text))
}

@Composable
private fun NoCamera() {
    Text(stringResource(R.string.library_no_camera), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun FolderCut(cut: Boolean) {
    if (cut) Text(pluralStringResource(R.plurals.library_folder_cut, MAX_FOLDER_FILES, MAX_FOLDER_FILES))
}
