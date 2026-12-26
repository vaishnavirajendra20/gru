package com.gru.app.feature.voice

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.voice.Narration

private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)

/**
 * "Read aloud" under a piece of text, and while it is being read, the sentence with the word being said marked
 * (plan T9.9.3), pause, stop, speed and voice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadAloudBar(
    text: String,
    label: Int = R.string.voice_read,
    viewModel: SpeakerViewModel = hiltViewModel(),
) {
    val now by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.stop()
    }
    val id = "$label:${text.hashCode()}"
    val mine = now?.takeIf { it.id == id }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (mine == null) {
            TextButton(onClick = { viewModel.speak(id, text) }, enabled = text.isNotBlank()) { Text(stringResource(label)) }
        } else if (mine.failed != null) {
            Text(stringResource(R.string.voice_no_voice), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = viewModel::stop) { Text(stringResource(R.string.voice_stop)) }
        } else {
            Spoken(mine)
            FlowRow {
                TextButton(onClick = { if (mine.paused) viewModel.resume() else viewModel.pause() }) {
                    Text(stringResource(if (mine.paused) R.string.voice_resume else R.string.voice_pause))
                }
                TextButton(onClick = viewModel::stop) { Text(stringResource(R.string.voice_stop)) }
                Speed(viewModel, id, text)
                Voices(viewModel, id, text)
            }
        }
    }
}

/** The words around the one being said, so that they can be followed. */
@Composable
private fun Spoken(now: Narration) {
    val word = now.word ?: return
    val from = now.text.lastIndexOfAny(charArrayOf('.', '?', '!', '\n'), word.first) + 1
    val stop = now.text.indexOfAny(charArrayOf('.', '?', '!', '\n'), word.last)
    val to = if (stop < 0) now.text.length else stop + 1
    val mark = SpanStyle(background = MaterialTheme.colorScheme.primaryContainer)
    Text(
        buildAnnotatedString {
            append(now.text.substring(from, word.first))
            pushStyle(mark)
            append(now.text.substring(word.first, word.last + 1))
            pop()
            append(now.text.substring(word.last + 1, to))
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** A change of speed or voice starts the reading again. */
@Composable
private fun Speed(
    viewModel: SpeakerViewModel,
    id: String,
    text: String,
) {
    var speed by remember { mutableFloatStateOf(viewModel.rate) }
    TextButton(onClick = {
        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
        viewModel.rate = speed
        viewModel.speak(id, text)
    }) { Text(stringResource(R.string.voice_speed, speed.toString())) }
}

@Composable
private fun Voices(
    viewModel: SpeakerViewModel,
    id: String,
    text: String,
) {
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    if (voices.size < 2) return
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.voice_choose)) }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        voices.forEachIndexed { index, voice ->
            DropdownMenuItem(
                text = { Text(stringResource(R.string.voice_number, index + 1, voice.value)) },
                onClick = {
                    open = false
                    viewModel.choose(voice)
                    viewModel.speak(id, text)
                },
            )
        }
    }
}
