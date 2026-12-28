package com.gru.app.feature.settings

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.modelmanager.CloudState
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.StudyCard
import com.gru.app.ui.common.readableWidth
import kotlinx.coroutines.flow.drop

/** A long list of models is cut here; any other can be typed. */
private const val MODELS_SHOWN = 12

@Composable
fun CloudScreen(
    onBack: () -> Unit,
    viewModel: CloudViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(Space.medium)
                .readableWidth(),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            ScreenHeader(stringResource(R.string.cloud_title), stringResource(R.string.display_back), onBack)
            Text(stringResource(R.string.cloud_intro))
            if (state.saved) Saved(state, viewModel)
            Sent()
            Add(form, viewModel)
        }
    }
}

@Composable
private fun Saved(
    state: CloudState,
    viewModel: CloudViewModel,
) {
    StudyCard(stringResource(R.string.cloud_saved)) {
        Row(
            Modifier.fillMaxWidth().toggleable(state.enabled, role = Role.Switch, onValueChange = viewModel::setEnabled),
            horizontalArrangement = Arrangement.spacedBy(Space.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.cloud_use, state.provider?.label.orEmpty(), state.model),
                Modifier.weight(1f),
            )
            Switch(state.enabled, onCheckedChange = null)
        }
        state.problem?.let {
            Text(
                stringResource(R.string.cloud_last_problem, stringResource(problem(it))),
                color = MaterialTheme.colorScheme.error,
            )
        }
        GruOutlinedButton(onClick = viewModel::remove) { Text(stringResource(R.string.cloud_remove)) }
    }
}

@Composable
private fun Sent() {
    StudyCard(stringResource(R.string.cloud_sent_title), quiet = true) {
        Text(stringResource(R.string.cloud_sent))
        Text(stringResource(R.string.cloud_stays))
        Text(stringResource(R.string.cloud_cost))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Add(
    form: CloudForm,
    viewModel: CloudViewModel,
) {
    StudyCard(stringResource(R.string.cloud_add)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            CloudProvider.entries.forEach {
                FilterChip(it == form.provider, { viewModel.choose(it) }, { Text(it.label) })
            }
        }
        KeyField(form, viewModel::typeKey)
        GruOutlinedButton(onClick = viewModel::listModels, enabled = form.canList) {
            Text(stringResource(R.string.cloud_list))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            form.models.take(MODELS_SHOWN).forEach {
                FilterChip(it == form.model, { viewModel.chooseModel(it) }, { Text(it) })
            }
        }
        OutlinedTextField(
            value = form.model,
            onValueChange = viewModel::chooseModel,
            label = { Text(stringResource(R.string.cloud_model)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Row(
            Modifier.fillMaxWidth().toggleable(form.agreed, role = Role.Checkbox, onValueChange = viewModel::agree),
            horizontalArrangement = Arrangement.spacedBy(Space.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(form.agreed, onCheckedChange = null)
            Text(stringResource(R.string.cloud_agree), Modifier.weight(1f))
        }
        GruButton(onClick = viewModel::connect, enabled = form.canConnect) { Text(stringResource(R.string.cloud_connect)) }
        if (form.busy) Text(stringResource(R.string.cloud_checking))
        form.error?.let { Text(stringResource(problem(it)), color = MaterialTheme.colorScheme.error) }
    }
}

/** Hidden as typed, and held in memory only: a saved screen state never contains the key. */
@Composable
private fun KeyField(
    form: CloudForm,
    onType: (String) -> Unit,
) {
    val field = remember(form.provider) { TextFieldState(form.key) }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect(onType) }
    // Cleared once the key has been saved.
    LaunchedEffect(form.key.isEmpty()) { if (form.key.isEmpty()) field.clearText() }
    OutlinedSecureTextField(
        state = field,
        label = { Text(stringResource(R.string.cloud_key)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@StringRes
private fun problem(error: AppError): Int =
    when (error) {
        AppError.CloudKeyRefused -> R.string.cloud_error_key
        AppError.CloudLimit -> R.string.cloud_error_limit
        AppError.CloudModelRefused -> R.string.cloud_error_model
        AppError.CloudUnavailable -> R.string.cloud_error_network
        else -> R.string.cloud_error_store
    }
