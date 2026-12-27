package com.gru.app.feature.library

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.core.model.MATCH_END
import com.gru.app.core.model.MATCH_START
import com.gru.app.core.model.SearchHit
import com.gru.app.core.retrieval.IndexStatus
import java.io.File

/** The library: import files, a folder or scanned pages, follow each import, and open, replace or remove. */
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onFind: (String, String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
    scanner: ScanViewModel = hiltViewModel(),
    browse: BrowseViewModel = hiltViewModel(),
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
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.library_back)) }
                    Text(
                        stringResource(R.string.library_title),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    AddButtons(add, photograph)
                    if (cameraMissing) NoCamera()
                    notice?.let { Notice(it) }
                    FolderCut(folderCut)
                    Tools(state, browse, { naming = true }, documents.isNotEmpty(), { export(null) })
                    ExportNotice(exported)
                    IndexNotice(index)
                    if (open != null) FolderTrail(state, browse)
                    if (documents.isEmpty()) Text(stringResource(R.string.library_empty))
                }
            }
            folderItems(state, browse)
            items(state.hits) { hit -> HitCard(hit) { viewModel.openAt(hit) { onFind(it, state.browse.search) } } }
            items(state.documents, key = { it.id }) { document ->
                val actions = actionsFor(document.id, viewModel, onOpen, add, export)
                DocumentCard(document, jobs[document.id], actions, state, browse)
            }
            // Reaching the end of a full page reads the next one.
            if (state.documents.size >= state.browse.limit) {
                item(key = "more") { LaunchedEffect(state.browse.limit) { browse.more() } }
            }
        }
    }
    if (naming) NameDialog(stringResource(R.string.library_new_folder), "", { naming = false }, browse::newFolder)
}

/** The folders of the open folder or, in a search, those whose name matches. */
private fun LazyListScope.folderItems(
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
    items(shown, key = { "folder-${it.id}" }) { FolderCard(it, state.folders, browse) }
    val nothing = shown.isEmpty() && state.documents.isEmpty() && state.hits.isEmpty()
    if (search.isNotEmpty() && nothing) {
        item { Text(stringResource(R.string.library_no_hits)) }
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

private class Pickers(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddButtons(
    add: Pickers,
    onScan: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

private fun actionsFor(
    id: String,
    viewModel: LibraryViewModel,
    onOpen: (String) -> Unit,
    add: Pickers,
    export: (String?) -> Unit,
) = DocumentActions(
    open = { onOpen(id) },
    replace = { add.replace(id) },
    retry = { viewModel.retry(id) },
    cancel = { viewModel.cancel(id) },
    remove = { viewModel.remove(id) },
    read = { viewModel.reread(id) },
    export = { export(id) },
)

private class DocumentActions(
    val open: () -> Unit,
    val replace: () -> Unit,
    val retry: () -> Unit,
    val cancel: () -> Unit,
    val remove: () -> Unit,
    val read: () -> Unit,
    val export: () -> Unit,
)

/** [job] is an import of this document that has not finished: its first one, or a replacement. */
@Composable
private fun DocumentCard(
    document: Document,
    job: ImportJob?,
    actions: DocumentActions,
    state: BrowseState,
    browse: BrowseViewModel,
) {
    var asking by rememberSaveable(document.id) { mutableStateOf(false) }
    var organising by rememberSaveable(document.id) { mutableStateOf(false) }
    val filing = state.filings[document.id] ?: Filing(document.id)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleLarge)
            DocumentLines(document, job)
            FiledLine(filing, state.folders)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImportButtons(document, job, actions)
                if (document.state == DocumentState.READY) {
                    Button(onClick = actions.open) { Text(stringResource(R.string.library_open)) }
                    if (job == null && document.textPages < document.pageCount) {
                        TextButton(onClick = actions.read) { Text(stringResource(R.string.library_read_scans)) }
                    }
                    if (job == null) {
                        TextButton(onClick = actions.replace) { Text(stringResource(R.string.library_replace)) }
                    }
                }
                if (document.state == DocumentState.READY) {
                    TextButton(onClick = { organising = true }) { Text(stringResource(R.string.library_organise)) }
                    TextButton(onClick = actions.export) { Text(stringResource(R.string.library_export)) }
                }
                TextButton(onClick = { asking = true }) { Text(stringResource(R.string.library_remove)) }
            }
        }
    }
    if (asking) RemoveDialog(document, { browse.footprint(document.id) }, { asking = false }, actions.remove)
    if (organising) OrganiseDialog(document.title, filing, state.folders, { organising = false }, browse::file)
}

@Composable
private fun NoCamera() {
    Text(stringResource(R.string.library_no_camera), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun FolderCut(cut: Boolean) {
    if (cut) Text(pluralStringResource(R.plurals.library_folder_cut, MAX_FOLDER_FILES, MAX_FOLDER_FILES))
}

/** Stopping an import that is running, or trying a failed one again. */
@Composable
private fun ImportButtons(
    document: Document,
    job: ImportJob?,
    actions: DocumentActions,
) {
    when {
        job != null && job.error == null -> {
            TextButton(onClick = actions.cancel) { Text(stringResource(R.string.library_cancel)) }
        }

        document.state == DocumentState.FAILED -> {
            if (job != null && canRetry(document.error)) {
                Button(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
            }
        }

        job != null -> {
            if (canRetry(job.error)) {
                Button(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
            }
            TextButton(onClick = actions.cancel) { Text(stringResource(R.string.library_dismiss)) }
        }
    }
}

@Composable
private fun FiledLine(
    filing: Filing,
    folders: List<Folder>,
) {
    val parts =
        listOfNotNull(
            filing.folderId?.let { folderName(folders, it) },
            filing.subject.ifEmpty { null },
            filing.tags.joinToString(", ").ifEmpty { null },
            if (filing.excluded) stringResource(R.string.library_not_in_questions) else null,
            if (filing.archived) stringResource(R.string.library_archived) else null,
        )
    if (parts.isNotEmpty()) Text(parts.joinToString(" \u00b7 "), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun DocumentLines(
    document: Document,
    job: ImportJob?,
) {
    if (job != null && job.error == null) {
        val progress =
            if (job.stage == ImportStage.PARSE && job.total > 0) {
                stringResource(R.string.library_reading, job.page, job.total)
            } else {
                stringResource(stepName(job.stage))
            }
        Text(progress)
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (document.state == DocumentState.READY) {
        Text(stringResource(R.string.library_ready, document.pageCount))
        if (document.textPages < document.pageCount) {
            Text(stringResource(R.string.library_no_text, document.pageCount - document.textPages))
        }
        // Pages with no text at all are counted by the line above.
        val unsure = document.doubtfulPages - (document.pageCount - document.textPages)
        if (unsure > 0) Text(stringResource(R.string.library_doubtful, unsure))
    }
    val error = job?.error ?: document.error
    if (error != null) {
        if (document.state == DocumentState.READY) Text(stringResource(R.string.library_replace_failed))
        Text(stringResource(messageFor(error)), color = MaterialTheme.colorScheme.error)
    }
}

/** The same file would fail the same way for these, so trying again is not offered. */
private fun canRetry(error: AppError?) =
    error !in setOf(AppError.UnsupportedFormat, AppError.FileTooLarge, AppError.FileProtected, AppError.ParseFailed)

@StringRes
private fun stepName(stage: ImportStage): Int =
    when (stage) {
        ImportStage.VALIDATE, ImportStage.COPY, ImportStage.HASH -> R.string.library_copying
        ImportStage.DETECT, ImportStage.PARSE, ImportStage.STRUCTURE -> R.string.library_step_reading
        else -> R.string.library_step_finishing
    }

@StringRes
private fun messageFor(error: AppError): Int =
    when (error) {
        AppError.UnsupportedFormat -> R.string.library_error_format
        AppError.FileTooLarge -> R.string.library_error_large
        AppError.FileProtected -> R.string.library_error_protected
        AppError.ParseFailed -> R.string.library_error_damaged
        AppError.StorageFull -> R.string.library_error_storage
        AppError.FileUnreadable -> R.string.library_error_unreadable
        AppError.Cancelled -> R.string.library_error_interrupted
        AppError.OutOfMemory -> R.string.library_error_memory
        else -> R.string.library_error_other
    }
