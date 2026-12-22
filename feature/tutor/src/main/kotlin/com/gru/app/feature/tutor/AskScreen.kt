package com.gru.app.feature.tutor

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError

@Composable
fun AskScreen(
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    viewModel: AskViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf("") }
    val activity = LocalActivity.current
    // Going to the background stops the model; turning the device does not.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.stop()
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.ask_back)) }
            Text(stringResource(R.string.ask_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.ask_note), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text(stringResource(R.string.ask_question)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.running) {
                    Button(onClick = viewModel::stop) { Text(stringResource(R.string.ask_stop)) }
                } else {
                    Button(onClick = { viewModel.send(question) }, enabled = question.isNotBlank()) {
                        Text(stringResource(R.string.ask_send))
                    }
                }
                if (state.phase == AskPhase.FAILED || state.phase == AskPhase.STOPPED) {
                    OutlinedButton(onClick = viewModel::retry) { Text(stringResource(R.string.ask_retry)) }
                }
                if (state.error == AppError.ModelMissing) {
                    TextButton(onClick = onOpenModels) { Text(stringResource(R.string.ask_models)) }
                }
            }
            Reply(state)
        }
    }
}

@Composable
private fun Reply(state: AskState) {
    if (state.answer.isNotEmpty()) SelectionContainer { Text(state.answer) }
    when (state.phase) {
        AskPhase.THINKING -> {
            Status(R.string.ask_thinking)
        }

        AskPhase.ANSWERING -> {
            Status(R.string.ask_answering)
        }

        AskPhase.STOPPED -> {
            Status(R.string.ask_stopped)
        }

        AskPhase.DONE -> {
            if (state.cutOff) Status(R.string.ask_cut)
        }

        AskPhase.FAILED -> {
            state.error?.let { Text(stringResource(messageFor(it)), color = MaterialTheme.colorScheme.error) }
        }

        AskPhase.IDLE -> {}
    }
}

@Composable
private fun Status(
    @StringRes text: Int,
) {
    Text(stringResource(text), style = MaterialTheme.typography.labelLarge)
}

@StringRes
private fun messageFor(error: AppError): Int =
    when (error) {
        AppError.ModelMissing -> R.string.ask_error_no_model
        AppError.PromptTooLong -> R.string.ask_error_long
        AppError.OutOfMemory -> R.string.ask_error_memory
        else -> R.string.ask_error_other
    }
