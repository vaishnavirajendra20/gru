package com.gru.app.feature.tutor

import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Role
import com.gru.app.core.safety.safetyMessage
import com.gru.app.core.voice.VoiceCommand
import com.gru.app.core.voice.VoiceCommands
import com.gru.app.ui.common.MathText

@Composable
fun AskScreen(
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    viewModel: AskViewModel = hiltViewModel(),
    onKeep: ((String) -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    // Going to the background stops the model; turning the device does not.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.stop()
    }
    val scroll = rememberScrollState()
    // Follow the newest text as it arrives.
    LaunchedEffect(state.messages.size, state.answer.length, state.phase) { scroll.animateScrollTo(scroll.maxValue) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.ask_back)) }
                Text(
                    stringResource(R.string.ask_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(stringResource(R.string.ask_note), style = MaterialTheme.typography.bodySmall)
                SessionMenu(state, viewModel)
                Transcript(state, onKeep)
                Reply(state)
            }
            Composer(state, viewModel, onOpenModels)
        }
    }
}

/** The question box and its buttons stay in view however long the conversation is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Composer(
    state: AskState,
    viewModel: AskViewModel,
    onOpenModels: () -> Unit,
) {
    var question by rememberSaveable { mutableStateOf("") }
    LocalMic.current { said ->
        when (VoiceCommands.parse(said)) {
            VoiceCommand.STOP -> {
                viewModel.stop()
            }

            VoiceCommand.SEND -> {
                viewModel.send(question)
                question = ""
            }

            else -> {
                question = listOf(question, said).filter(String::isNotBlank).joinToString(" ")
            }
        }
    }
    OutlinedTextField(
        value = question,
        onValueChange = { question = it },
        label = { Text(stringResource(R.string.ask_question)) },
        modifier = Modifier.fillMaxWidth(),
        maxLines = 4,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.running) {
            Button(onClick = viewModel::stop) { Text(stringResource(R.string.ask_stop)) }
        } else {
            Button(
                onClick = {
                    viewModel.send(question)
                    question = ""
                },
                enabled = question.isNotBlank(),
            ) { Text(stringResource(R.string.ask_send)) }
        }
        if (state.canRetry) {
            OutlinedButton(onClick = viewModel::retry) { Text(stringResource(R.string.ask_retry)) }
        }
        if (state.error == AppError.ModelMissing) {
            TextButton(onClick = onOpenModels) { Text(stringResource(R.string.ask_models)) }
        }
    }
}

/** Every message kept; the model may see only the newest of them. */
@Composable
private fun Transcript(
    state: AskState,
    onKeep: ((String) -> Unit)?,
) {
    state.earlier?.let {
        val note = if (it.byModel) R.string.ask_summarised else R.string.ask_left_out
        Text(stringResource(note), style = MaterialTheme.typography.bodySmall)
    }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var asked = ""
            state.messages.forEach { message ->
                if (message.role == Role.USER) asked = message.text
                Column {
                    val who = if (message.role == Role.USER) R.string.ask_you else R.string.ask_model
                    Text(stringResource(who), style = MaterialTheme.typography.labelMedium)
                    if (message.role == Role.USER) Text(message.text) else MathText(message.text)
                    if (message.role != Role.USER) {
                        Checks(asked, message.text)
                        LocalSpeaker.current(message.text, false)
                    }
                    if (onKeep != null && message.role != Role.USER) {
                        TextButton(onClick = { onKeep(message.text) }) { Text(stringResource(R.string.ask_add_to_page)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Reply(state: AskState) {
    state.safety?.let { Text(stringResource(safetyMessage(it))) }
    if (state.answer.isNotEmpty()) MathText(state.answer)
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
