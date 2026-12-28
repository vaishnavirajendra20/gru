package com.gru.app.feature.tutor

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AppError
import com.gru.app.core.model.Role
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.safety.safetyMessage
import com.gru.app.core.voice.VoiceCommand
import com.gru.app.core.voice.VoiceCommands
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruOutlinedButton
import com.gru.app.ui.common.MathText
import com.gru.app.ui.common.ScreenHeader
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.readableWidth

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
    var question by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    val fresh = state.isFresh
    // Follow the newest text as it arrives; a screen with nothing said yet stays at its top.
    LaunchedEffect(state.messages.size, state.answer.length, state.phase) {
        if (!fresh) scroll.animateScrollTo(scroll.maxValue)
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.safeDrawingPadding().padding(horizontal = Space.medium, vertical = Space.small).readableWidth()) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(Space.medium),
            ) {
                ScreenHeader(
                    stringResource(R.string.ask_title),
                    stringResource(R.string.ask_back),
                    onBack,
                    stringResource(R.string.ask_note),
                )
                SessionMenu(state, viewModel)
                if (fresh) Landing(state, onSuggest = { question = it }, onOpen = viewModel::open)
                Transcript(state, onKeep)
                Reply(state)
            }
            Composer(state, question, { question = it }, viewModel, onOpenModels)
        }
    }
}

private val AskState.isFresh
    get() = messages.isEmpty() && answer.isEmpty() && safety == null && phase == AskPhase.IDLE

/** The question box and its buttons stay in view however long the conversation is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Composer(
    state: AskState,
    question: String,
    onQuestion: (String) -> Unit,
    viewModel: AskViewModel,
    onOpenModels: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(Space.small)) {
            LocalMic.current { said ->
                when (VoiceCommands.parse(said)) {
                    VoiceCommand.STOP -> {
                        viewModel.stop()
                    }

                    VoiceCommand.SEND -> {
                        if (viewModel.send(question)) onQuestion("")
                    }

                    else -> {
                        onQuestion(listOf(question, said).filter(String::isNotBlank).joinToString(" "))
                    }
                }
            }
            OutlinedTextField(
                value = question,
                onValueChange = onQuestion,
                label = { Text(stringResource(R.string.ask_question)) },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                if (state.running) {
                    GruButton(onClick = viewModel::stop) { Text(stringResource(R.string.ask_stop)) }
                } else {
                    GruButton(
                        onClick = {
                            viewModel.send(question)
                            onQuestion("")
                        },
                        enabled = question.isNotBlank(),
                    ) { Text(stringResource(R.string.ask_send)) }
                }
                if (state.canRetry) {
                    GruOutlinedButton(onClick = viewModel::retry) { Text(stringResource(R.string.ask_retry)) }
                }
                if (state.error == AppError.ModelMissing) {
                    TextButton(onClick = onOpenModels) { Text(stringResource(R.string.ask_models)) }
                }
            }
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
        Column(verticalArrangement = Arrangement.spacedBy(Space.medium)) {
            var asked = ""
            state.messages.forEach { message ->
                if (message.role == Role.USER) {
                    asked = message.text
                    Asked(message.text)
                } else {
                    Answered(asked, message, onKeep)
                }
            }
        }
    }
}

/** What the student wrote: a tinted slip on their side of the page. */
@Composable
private fun Asked(text: String) {
    Box(Modifier.fillMaxWidth().padding(start = 40.dp), contentAlignment = Alignment.CenterEnd) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
            Column(Modifier.padding(horizontal = Space.medium, vertical = Space.small)) {
                Text(stringResource(R.string.ask_you), style = MaterialTheme.typography.labelMedium)
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** What the model wrote: the full width of a sheet, so that long working reads comfortably. */
@Composable
private fun Answered(
    asked: String,
    message: StoredMessage,
    onKeep: ((String) -> Unit)?,
) {
    val text = message.text
    Sheet {
        Text(
            whoWrote(message.source),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        MathText(text)
        Checks(asked, text)
        LocalSpeaker.current(text, false)
        if (onKeep != null) {
            TextButton(onClick = { onKeep(text) }) { Text(stringResource(R.string.ask_add_to_page)) }
        }
    }
}

@Composable
private fun whoWrote(source: String?): String =
    when (source) {
        null -> stringResource(R.string.ask_model)
        StoredMessage.ON_DEVICE_FALLBACK -> stringResource(R.string.ask_model_fallback)
        else -> stringResource(R.string.ask_model_cloud, source)
    }

@Composable
private fun Sheet(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        ProvideTextStyle(MaterialTheme.typography.bodyLarge) {
            Column(Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small), content = content)
        }
    }
}

@Composable
private fun Reply(state: AskState) {
    state.safety?.let { Text(stringResource(safetyMessage(it))) }
    if (state.answer.isNotEmpty()) {
        Sheet {
            Text(whoWrote(state.source), style = MaterialTheme.typography.labelMedium)
            MathText(state.answer)
        }
    }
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
        AppError.CloudKeyRefused -> R.string.ask_error_cloud_key
        AppError.CloudLimit -> R.string.ask_error_cloud_limit
        AppError.CloudModelRefused -> R.string.ask_error_cloud_model
        AppError.CloudUnavailable -> R.string.ask_error_cloud
        else -> R.string.ask_error_other
    }
