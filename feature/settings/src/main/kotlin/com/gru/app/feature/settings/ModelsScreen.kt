package com.gru.app.feature.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RawRes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.gru.app.core.model.ModelPurpose
import com.gru.app.core.modelmanager.Feature
import com.gru.app.core.modelmanager.FeatureState
import com.gru.app.core.modelmanager.Fit
import com.gru.app.core.modelmanager.Level
import com.gru.app.core.modelmanager.LifecycleState
import com.gru.app.core.modelmanager.LifecycleStatus
import com.gru.app.core.modelmanager.ModelState
import com.gru.app.core.modelmanager.ModelStatus
import com.gru.app.core.modelmanager.UnloadReason
import com.gru.app.core.modelmanager.featureReport
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.Mono
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.SureButton
import com.gru.app.ui.common.readableWidth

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
            modifier =
                Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Space.medium)
                    .readableWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenHeader(
                stringResource(R.string.models_title),
                stringResource(R.string.models_back),
                onBack,
                stringResource(R.string.models_intro),
            )
            val cloudState by viewModel.cloud.collectAsStateWithLifecycle()
            val cloud = cloudState.provider?.label?.takeIf { cloudState.enabled }
            InUse(models, cloud)
            val device = viewModel.device
            Text(
                stringResource(R.string.models_device, device.totalRamMb, device.availableRamMb, device.freeStorageMb),
                style = MaterialTheme.typography.bodySmall,
            )
            val used = Formatter.formatShortFileSize(LocalContext.current, models.sumOf(::bytesOnDevice))
            Text(stringResource(R.string.models_used, used), style = MaterialTheme.typography.bodySmall)
            WhatWorks(featureReport(models, cloud != null))
            models.forEach { ModelCard(it, memory, viewModel) }
        }
    }
}

/** Which tutor model is in memory, said before anything else. */
@Composable
private fun InUse(
    models: List<ModelStatus>,
    cloud: String?,
) {
    val tutor = models.firstOrNull { it.state == ModelState.Loaded && it.model.asset.purpose == ModelPurpose.LANGUAGE }
    GruCard(
        Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            if (cloud != null) {
                stringResource(R.string.models_cloud_in_use, cloud)
            } else if (tutor == null) {
                stringResource(R.string.models_none_in_use)
            } else {
                stringResource(R.string.models_in_use, tutor.model.name)
            },
            Modifier.padding(Space.medium),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Each part of the app as it is now, and what would change it. */
@Composable
private fun WhatWorks(report: List<FeatureState>) {
    GruCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.works_title), style = MaterialTheme.typography.titleLarge)
            report.forEach { state ->
                val words = wordsFor(state.feature)
                val level =
                    when (state.level) {
                        Level.FULL -> R.string.works_full
                        Level.REDUCED -> R.string.works_reduced
                        Level.OFF -> R.string.works_off
                    }
                val line = stringResource(R.string.works_line, stringResource(words.name), stringResource(level))
                Text(line, style = MaterialTheme.typography.labelLarge)
                if (state.level != Level.FULL) {
                    val why = if (state.canRun) words.missing else R.string.works_cannot
                    Text(stringResource(why), style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(stringResource(R.string.works_rest), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private class FeatureWords(
    @param:StringRes val name: Int,
    @param:StringRes val missing: Int,
)

private fun wordsFor(feature: Feature) =
    when (feature) {
        Feature.TUTOR -> FeatureWords(R.string.works_tutor, R.string.works_tutor_missing)
        Feature.SEARCH -> FeatureWords(R.string.works_search, R.string.works_search_missing)
        Feature.SCANS -> FeatureWords(R.string.works_scans, R.string.works_scans_missing)
        Feature.EQUATIONS -> FeatureWords(R.string.works_equations, R.string.works_equations_missing)
        Feature.HANDWRITING -> FeatureWords(R.string.works_writing, R.string.works_writing_missing)
        Feature.SPEECH -> FeatureWords(R.string.works_speech, R.string.works_speech_missing)
        Feature.TEST_WRITING -> FeatureWords(R.string.works_tests, R.string.works_tests_missing)
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelCard(
    status: ModelStatus,
    memory: LifecycleStatus,
    viewModel: ModelsViewModel,
) {
    val id = status.model.asset.id
    // While copying, progress is measured against the newest file, which is the one being imported.
    val total = if (status.state is ModelState.Importing) status.model.asset.sizeBytes else status.active.asset.sizeBytes
    var showLicence by rememberSaveable(id) { mutableStateOf(false) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.import(id, uri)
        }
    GruCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(status.model.name, style = MaterialTheme.typography.titleLarge)
            if (status.recommended) {
                Text(stringResource(R.string.models_recommended), style = MaterialTheme.typography.labelMedium)
            }
            Text(stringResource(fitText(status.fit)), style = MaterialTheme.typography.bodySmall)
            useOf(status.model.asset.purpose)?.let { Text(stringResource(it)) }
            if (status.updateAvailable) Text(stringResource(R.string.models_update, status.model.asset.version))
            Details(status, total)
            // While loaded, what matters is whether it is actually in memory.
            if (status.state == ModelState.Loaded) MemoryLines(memory) else StateLine(status.state, total)
            if (memory.interrupted == id && status.state == ModelState.Installed) {
                Text(stringResource(R.string.models_interrupted))
            }
            status.error?.let { Text(stringResource(messageFor(it)), color = MaterialTheme.colorScheme.error) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!status.licenceAccepted) {
                    GruButton(onClick = { showLicence = true }) { Text(stringResource(R.string.models_read_licence)) }
                } else {
                    Actions(status, viewModel) { picker.launch(arrayOf("*/*")) }
                }
            }
            if (status.licenceAccepted) {
                TextButton(onClick = { showLicence = true }) { Text(stringResource(R.string.models_view_licence)) }
            }
            if (status.state == ModelState.Installed) {
                VersionActions(status, viewModel) { picker.launch(arrayOf("*/*")) }
            }
        }
    }
    if (showLicence) {
        LicenceDialog(
            licenceOf(status.model.asset.licenceId),
            onAccept = {
                viewModel.acceptLicence(id)
                showLicence = false
            },
            onClose = { showLicence = false },
        )
    }
}

/** The particulars of the file, shown when asked for. */
@Composable
private fun Details(
    status: ModelStatus,
    total: Long,
) {
    var open by rememberSaveable(status.model.asset.id) { mutableStateOf(false) }
    val size = Formatter.formatShortFileSize(LocalContext.current, total)
    Text(
        stringResource(R.string.models_file, status.model.fileName, size),
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = Mono),
    )
    TextButton(onClick = { open = !open }) { Text(stringResource(R.string.models_details)) }
    if (!open) return
    val needs = Formatter.formatShortFileSize(LocalContext.current, status.model.asset.minRamMb * BYTES_PER_MB)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.models_version, status.active.asset.version),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Mono),
        )
        Text(stringResource(R.string.models_source, status.model.source), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.models_needs_memory, needs), style = MaterialTheme.typography.bodySmall)
        val licence = licenceOf(status.model.asset.licenceId)
        Text(stringResource(R.string.models_licence, licence.name), style = MaterialTheme.typography.bodySmall)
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
            GruButton(onClick = onImport) { Text(stringResource(R.string.models_import)) }
        }

        is ModelState.Importing -> {
            GruOutlinedButton(onClick = viewModel::cancelImport) { Text(stringResource(R.string.models_cancel)) }
        }

        ModelState.Installed -> {
            // A search model is used when needed; there is nothing to load.
            if (status.model.asset.purpose == ModelPurpose.LANGUAGE) LoadButton(status.fit) { viewModel.load(id, it) }
            SureButton(stringResource(R.string.models_remove)) { viewModel.remove(id) }
        }

        ModelState.Loaded -> {
            GruButton(onClick = viewModel::unload) { Text(stringResource(R.string.models_unload)) }
        }

        is ModelState.Checking, ModelState.Loading -> {}
    }
}

/** A memory warning can be overridden after saying yes; an unsupported device cannot. */
@Composable
private fun LoadButton(
    fit: Fit,
    onLoad: (anyway: Boolean) -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    when (fit) {
        Fit.GOOD -> {
            GruButton(onClick = { onLoad(false) }) { Text(stringResource(R.string.models_load)) }
        }

        Fit.UNSUPPORTED -> {}

        else -> {
            GruOutlinedButton(onClick = { asking = true }) { Text(stringResource(R.string.models_load_anyway)) }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.models_load_anyway)) },
            text = { Text(stringResource(R.string.models_load_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onLoad(true)
                    },
                ) { Text(stringResource(R.string.models_load_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.models_licence_close)) }
            },
        )
    }
}

/** Updating, rolling back and clearing the version that is not in use. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VersionActions(
    status: ModelStatus,
    viewModel: ModelsViewModel,
    onImport: () -> Unit,
) {
    val id = status.model.asset.id
    if (status.updateAvailable) {
        GruButton(onClick = onImport) { Text(stringResource(R.string.models_import_update)) }
    }
    status.other?.let { other ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GruOutlinedButton(onClick = { viewModel.switchVersion(id) }) {
                Text(stringResource(R.string.models_switch, other.asset.version))
            }
            SureButton(stringResource(R.string.models_remove_other, other.asset.version)) { viewModel.removeOther(id) }
        }
    }
}

@StringRes
private fun fitText(fit: Fit): Int =
    when (fit) {
        Fit.GOOD -> R.string.models_fit_good
        Fit.LOW_MEMORY_NOW -> R.string.models_fit_low
        Fit.TOO_LITTLE_MEMORY -> R.string.models_fit_small
        Fit.UNSUPPORTED -> R.string.models_fit_unsupported
    }

@Composable
private fun LicenceDialog(
    of: Licence,
    onAccept: () -> Unit,
    onClose: () -> Unit,
) {
    val resources = LocalResources.current
    val licence = remember(resources, of) { resources.openRawResource(of.text).bufferedReader().use { it.readText() } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.models_licence_title)) },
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
private const val BYTES_PER_MB = 1024L * 1024

private class Licence(
    val name: String,
    @param:RawRes val text: Int,
)

/** The catalogue's test holds its licences to the ones listed here. */
private fun licenceOf(id: String): Licence =
    if (id == "mit") Licence("MIT", R.raw.licence_mit) else Licence("Apache 2.0", R.raw.licence_apache_2_0)

/** Every version of a model that is on the device takes room, not only the one in use. */
private fun bytesOnDevice(status: ModelStatus): Long =
    if (status.state == ModelState.NotInstalled || status.state is ModelState.Importing) {
        0L
    } else {
        status.active.asset.sizeBytes + (status.other?.asset?.sizeBytes ?: 0L)
    }

/** What a model that is not the tutor is for. */
private fun useOf(purpose: ModelPurpose): Int? =
    when (purpose) {
        ModelPurpose.LANGUAGE -> null
        ModelPurpose.SEARCH -> R.string.models_search_use
        ModelPurpose.READING -> R.string.models_reading_use
        ModelPurpose.FORMULA -> R.string.models_formula_use
        ModelPurpose.QUESTIONS -> R.string.models_questions_use
        ModelPurpose.HANDWRITING -> R.string.models_handwriting_use
        ModelPurpose.SPEECH -> R.string.models_speech_use
    }
