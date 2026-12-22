package com.gru.app.feature.library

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
import androidx.compose.material3.Surface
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.ingestion.ImportStatus
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Document
import com.gru.app.core.model.DocumentState

/** Minimal library of plan Part 2.11: import a PDF, see its state, retry or remove it. */
@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val untitled = stringResource(R.string.library_untitled)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.import(uri, untitled)
        }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.library_back)) }
                    Text(stringResource(R.string.library_title), style = MaterialTheme.typography.headlineMedium)
                    Button(
                        onClick = { picker.launch(arrayOf("application/pdf")) },
                        enabled = !status.copying && status.working == null,
                    ) { Text(stringResource(R.string.library_import)) }
                    Notice(status)
                    if (documents.isEmpty()) Text(stringResource(R.string.library_empty))
                }
            }
            items(documents, key = { it.id }) { document ->
                DocumentCard(document, status, { viewModel.retry(document.id) }) { viewModel.remove(document.id) }
            }
        }
    }
}

@Composable
private fun Notice(status: ImportStatus) {
    if (status.copying) {
        Text(stringResource(R.string.library_copying))
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (status.duplicate) Text(stringResource(R.string.library_duplicate))
    status.error?.let { Text(stringResource(messageFor(it)), color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun DocumentCard(
    document: Document,
    status: ImportStatus,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    var asking by rememberSaveable(document.id) { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleLarge)
            when (document.state) {
                DocumentState.IMPORTING -> {
                    Text(stringResource(R.string.library_reading, status.page, status.total))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                DocumentState.READY -> {
                    Text(stringResource(R.string.library_ready, document.pageCount))
                    if (document.textPages < document.pageCount) {
                        Text(stringResource(R.string.library_no_text, document.pageCount - document.textPages))
                    }
                }

                DocumentState.FAILED -> {
                    Text(
                        stringResource(messageFor(document.error ?: AppError.Unknown)),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (document.state != DocumentState.IMPORTING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (document.state == DocumentState.FAILED) {
                        Button(onClick = onRetry) { Text(stringResource(R.string.library_retry)) }
                    }
                    TextButton(onClick = { asking = true }) { Text(stringResource(R.string.library_remove)) }
                }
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
                        onRemove()
                    },
                ) { Text(stringResource(R.string.library_remove)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.library_keep)) } },
        )
    }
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
        else -> R.string.library_error_other
    }
