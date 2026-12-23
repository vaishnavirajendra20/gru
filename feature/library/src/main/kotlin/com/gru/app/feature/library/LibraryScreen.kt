package com.gru.app.feature.library

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
    viewModel: LibraryViewModel = hiltViewModel(),
    scanner: ScanViewModel = hiltViewModel(),
) {
    val scan by scanner.state.collectAsStateWithLifecycle()
    var cameraMissing by rememberSaveable { mutableStateOf(false) }
    val photograph = rememberCamera(scanner::photographed) { cameraMissing = true }
    if (scan.open) {
        BackHandler(onBack = scanner::cancel)
        ScanScreen(scan, scanner, photograph)
        return
    }
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val index by viewModel.index.collectAsStateWithLifecycle()
    val add = rememberPickers(viewModel, documents)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.library_back)) }
                    Text(stringResource(R.string.library_title), style = MaterialTheme.typography.headlineMedium)
                    AddButtons(add, photograph)
                    if (cameraMissing) {
                        Text(stringResource(R.string.library_no_camera), color = MaterialTheme.colorScheme.error)
                    }
                    notice?.let { Notice(it) }
                    if (documents.isEmpty()) {
                        Text(stringResource(R.string.library_empty))
                    } else {
                        SearchBox(search, viewModel::search)
                        IndexNotice(index)
                    }
                }
            }
            items(search.hits) { HitCard(it) }
            items(documents, key = { it.id }) { document ->
                val actions =
                    DocumentActions(
                        open = { onOpen(document.id) },
                        replace = { add.replace(document.id) },
                        retry = { viewModel.retry(document.id) },
                        cancel = { viewModel.cancel(document.id) },
                        remove = { viewModel.remove(document.id) },
                        read = { viewModel.reread(document.id) },
                    )
                DocumentCard(document, jobs[document.id], actions)
            }
        }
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

@Composable
private fun AddButtons(
    add: Pickers,
    onScan: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = add.files) { Text(stringResource(R.string.library_import)) }
        OutlinedButton(onClick = add.folder) { Text(stringResource(R.string.library_import_folder)) }
        OutlinedButton(onClick = onScan) { Text(stringResource(R.string.library_scan)) }
    }
}

@Composable
private fun SearchBox(
    search: SearchState,
    onSearch: (String) -> Unit,
) {
    OutlinedTextField(
        value = search.query,
        onValueChange = onSearch,
        label = { Text(stringResource(R.string.library_search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (search.query.isNotBlank() && search.hits.isEmpty()) Text(stringResource(R.string.library_no_hits))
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
private fun HitCard(hit: SearchHit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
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

private class DocumentActions(
    val open: () -> Unit,
    val replace: () -> Unit,
    val retry: () -> Unit,
    val cancel: () -> Unit,
    val remove: () -> Unit,
    val read: () -> Unit,
)

/** [job] is an import of this document that has not finished: its first one, or a replacement. */
@Composable
private fun DocumentCard(
    document: Document,
    job: ImportJob?,
    actions: DocumentActions,
) {
    var asking by rememberSaveable(document.id) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleLarge)
            DocumentLines(document, job)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    job != null && job.error == null -> {
                        TextButton(onClick = actions.cancel) { Text(stringResource(R.string.library_cancel)) }
                    }

                    document.state == DocumentState.FAILED -> {
                        if (job != null) Button(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
                    }

                    job != null -> {
                        Button(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
                        TextButton(onClick = actions.cancel) { Text(stringResource(R.string.library_dismiss)) }
                    }
                }
                if (document.state == DocumentState.READY) {
                    Button(onClick = actions.open) { Text(stringResource(R.string.library_open)) }
                    if (job == null && document.textPages < document.pageCount) {
                        TextButton(onClick = actions.read) { Text(stringResource(R.string.library_read_scans)) }
                    }
                    if (job == null) {
                        TextButton(onClick = actions.replace) { Text(stringResource(R.string.library_replace)) }
                    }
                }
                TextButton(onClick = { asking = true }) { Text(stringResource(R.string.library_remove)) }
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.library_remove)) },
            text = { Text(stringResource(R.string.library_remove_warning, document.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        actions.remove()
                    },
                ) { Text(stringResource(R.string.library_remove)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.library_keep)) } },
        )
    }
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
