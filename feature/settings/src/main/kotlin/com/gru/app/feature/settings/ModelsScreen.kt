package com.gru.app.feature.settings

import android.text.format.Formatter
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.modelmanager.LifecycleState
import com.gru.app.core.modelmanager.LifecycleStatus
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.modelmanager.ModelStatus
import com.gru.app.core.modelmanager.UnloadReason

/** Model screen (S-17), the first slice of the model manager of Part 2.9. */
@Composable
fun ModelsScreen(
    onBack: () -> Unit,
    viewModel: ModelsViewModel = hiltViewModel(),
) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val memory by viewModel.memory.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.models_back)) }
            Text(stringResource(R.string.models_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.models_intro))
            models.forEach { ModelCard(it, memory, viewModel) }
        }
    }
}

@Composable
private fun ModelCard(
    status: ModelStatus,
    memory: LifecycleStatus,
    viewModel: ModelsViewModel,
) {
    val id = status.model.asset.id
    val total = status.model.asset.sizeBytes
    var showLicence by rememberSaveable(id) { mutableStateOf(false) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.import(id, uri)
        }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(status.model.name, style = MaterialTheme.typography.titleLarge)
            val size = Formatter.formatShortFileSize(LocalContext.current, total)
            Text(stringResource(R.string.models_file, status.model.fileName, size))
            Text(stringResource(R.string.models_source, status.model.source), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.models_licence), style = MaterialTheme.typography.bodySmall)
            // While loaded, what matters is whether it is actually in memory.
            if (status.state == ModelState.Loaded) MemoryLines(memory) else StateLine(status.state, total)
            if (memory.interrupted == id && status.state == ModelState.Installed) {
                Text(stringResource(R.string.models_interrupted))
            }
            status.error?.let { Text(stringResource(messageFor(it)), color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!status.licenceAccepted) {
                    Button(onClick = { showLicence = true }) { Text(stringResource(R.string.models_read_licence)) }
                } else {
                    Actions(status, viewModel) { picker.launch(arrayOf("*/*")) }
                }
            }
        }
    }
    if (showLicence) {
        LicenceDialog(
            onAccept = {
                viewModel.acceptLicence(id)
                showLicence = false
            },
            onClose = { showLicence = false },
        )
    }
}

@Composable
private fun StateLine(
    state: ModelState,
    total: Long,
) {
    fun percent(done: Long) = (done * PERCENT / total).toInt()
    val text =
        when (state) {
            ModelState.NotInstalled -> stringResource(R.string.models_state_not_installed)
            is ModelState.Importing -> stringResource(R.string.models_state_importing, percent(state.doneBytes))
            ModelState.Installed -> stringResource(R.string.models_state_installed)
            is ModelState.Checking -> stringResource(R.string.models_state_checking, percent(state.doneBytes))
            ModelState.Loading -> stringResource(R.string.models_state_loading)
            ModelState.Loaded -> stringResource(R.string.models_state_loaded)
        }
    Text(text, style = MaterialTheme.typography.labelLarge)
    when (state) {
        is ModelState.Importing -> {
            LinearProgressIndicator({ state.doneBytes.toFloat() / total }, Modifier.fillMaxWidth())
        }

        is ModelState.Checking -> {
            LinearProgressIndicator({ state.doneBytes.toFloat() / total }, Modifier.fillMaxWidth())
        }

        ModelState.Loading -> {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        else -> {}
    }
}

@Composable
private fun MemoryLines(memory: LifecycleStatus) {
    val paused = memory.paused
    val text =
        when {
            memory.state == LifecycleState.BUSY -> R.string.models_state_busy
            memory.state == LifecycleState.LOADING -> R.string.models_state_loading
            memory.state == LifecycleState.FAILED -> R.string.models_state_reload_failed
            paused == UnloadReason.IDLE -> R.string.models_state_paused_idle
            paused == UnloadReason.MEMORY -> R.string.models_state_paused_memory
            paused == UnloadReason.HEAT -> R.string.models_state_paused_heat
            else -> R.string.models_state_loaded
        }
    Text(stringResource(text), style = MaterialTheme.typography.labelLarge)
    val accelerator = memory.accelerator
    val ram = memory.estimatedRamMb
    if (accelerator != null && ram != null && paused == null) {
        Text(stringResource(R.string.models_memory, accelerator.name, ram), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Actions(
    status: ModelStatus,
    viewModel: ModelsViewModel,
    onImport: () -> Unit,
) {
    val id = status.model.asset.id
    when (status.state) {
        ModelState.NotInstalled -> {
            Button(onClick = onImport) { Text(stringResource(R.string.models_import)) }
        }

        is ModelState.Importing -> {
            OutlinedButton(onClick = viewModel::cancelImport) { Text(stringResource(R.string.models_cancel)) }
        }

        ModelState.Installed -> {
            Button(onClick = { viewModel.load(id) }) { Text(stringResource(R.string.models_load)) }
            OutlinedButton(onClick = { viewModel.remove(id) }) { Text(stringResource(R.string.models_remove)) }
        }

        ModelState.Loaded -> {
            Button(onClick = viewModel::unload) { Text(stringResource(R.string.models_unload)) }
        }

        is ModelState.Checking, ModelState.Loading -> {}
    }
}

@Composable
private fun LicenceDialog(
    onAccept: () -> Unit,
    onClose: () -> Unit,
) {
    val resources = LocalResources.current
    val licence = remember(resources) { resources.openRawResource(R.raw.licence_apache_2_0).bufferedReader().use { it.readText() } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.models_licence)) },
        text = { Text(licence, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.models_licence_accept)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.models_licence_close)) } },
    )
}

@StringRes
private fun messageFor(error: AppError): Int =
    when (error) {
        AppError.ModelCorrupt -> R.string.models_error_corrupt
        AppError.FileUnreadable -> R.string.models_error_unreadable
        AppError.StorageFull -> R.string.models_error_storage
        AppError.ModelMissing -> R.string.models_error_missing
        AppError.ModelIncompatible -> R.string.models_error_incompatible
        AppError.OutOfMemory -> R.string.models_error_memory
        AppError.LicenceNotAccepted -> R.string.models_error_licence
        else -> R.string.models_error_other
    }

private const val PERCENT = 100
