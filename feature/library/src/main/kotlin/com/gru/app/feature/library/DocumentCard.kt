package com.gru.app.feature.library

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState
import com.gru.app.core.model.Filing
import com.gru.app.core.model.Folder
import com.gru.app.core.model.ImportJob
import com.gru.app.core.model.ImportStage
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.Space

internal fun actionsFor(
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

internal class DocumentActions(
    val open: () -> Unit,
    val replace: () -> Unit,
    val retry: () -> Unit,
    val cancel: () -> Unit,
    val remove: () -> Unit,
    val read: () -> Unit,
    val export: () -> Unit,
)

private val SMALL_COVER = 72.dp

/** [job] is an import of this document that has not finished: its first one, or a replacement. */
@Composable
internal fun DocumentCard(
    document: Document,
    job: ImportJob?,
    actions: DocumentActions,
    state: BrowseState,
    browse: BrowseViewModel,
    cover: suspend (Document) -> Bitmap?,
) {
    var asking by rememberSaveable(document.id) { mutableStateOf(false) }
    var organising by rememberSaveable(document.id) { mutableStateOf(false) }
    val filing = state.filings[document.id] ?: Filing(document.id)
    var more by rememberSaveable(document.id) { mutableStateOf(false) }
    val ready = document.state == DocumentState.READY
    GruCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.medium)) {
                Cover(document, cover, Modifier.width(SMALL_COVER))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(document.title, style = MaterialTheme.typography.titleLarge)
                    DocumentLines(document, job)
                    FiledLine(filing, state.folders)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                ImportButtons(document, job, actions)
                if (ready) {
                    GruButton(onClick = actions.open) { Text(stringResource(R.string.library_open)) }
                    if (job == null && document.textPages < document.pageCount) {
                        TextButton(onClick = actions.read) { Text(stringResource(R.string.library_read_scans)) }
                    }
                    MoreButton(more) { more = !more }
                }
                if (ready && more) {
                    if (job == null) {
                        TextButton(onClick = actions.replace) { Text(stringResource(R.string.library_replace)) }
                    }
                    TextButton(onClick = { organising = true }) { Text(stringResource(R.string.library_organise)) }
                    TextButton(onClick = actions.export) { Text(stringResource(R.string.library_export)) }
                }
                // A file that never imported has nothing else to offer, so removing it is not tucked away.
                if (!ready || more) {
                    TextButton(onClick = { asking = true }) { Text(stringResource(R.string.library_remove)) }
                }
            }
        }
    }
    if (asking) RemoveDialog(document, { browse.footprint(document.id) }, { asking = false }, actions.remove)
    if (organising) OrganiseDialog(document.title, filing, state.folders, { organising = false }, browse::file)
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
                GruButton(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
            }
        }

        job != null -> {
            if (canRetry(job.error)) {
                GruButton(onClick = actions.retry) { Text(stringResource(R.string.library_retry)) }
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
internal fun messageFor(error: AppError): Int =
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
