package com.gru.app.feature.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Held longer than this, letting go stops listening (push to talk); a shorter press leaves it on until the next. */
private const val HELD_MS = 600L

/**
 * A button that listens and gives [onText] what was said, to be put in a question box and checked before it is sent.
 * [id] keeps the microphones of different boxes apart.
 */
@Composable
fun VoiceInput(
    id: String,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VoiceViewModel = hiltViewModel(key = "voice-$id"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val heard by rememberUpdatedState(onText)
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.start() else viewModel.denied()
        }
    // The microphone is never left open behind the student's back.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.cancel()
    }
    LaunchedEffect(state) {
        (state as? VoiceState.Heard)?.takeUnless { it.taken }?.let {
            viewModel.taken()
            heard(it.text)
        }
    }

    val listening by rememberUpdatedState(state == VoiceState.Listening)
    val press = {
        val allowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        when {
            listening -> viewModel.stop()
            allowed -> viewModel.start()
            else -> ask.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val latest by rememberUpdatedState(press)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MicButton(state, { latest() }) { viewModel.stop() }
        Said(state)
    }
}

@Composable
private fun MicButton(
    state: VoiceState,
    onPress: () -> Unit,
    onLetGo: () -> Unit,
) {
    val listening = state == VoiceState.Listening
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (listening) colors.errorContainer else colors.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick {
                        onPress()
                        true
                    }
                }.pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            val down = System.currentTimeMillis()
                            onPress()
                            if (tryAwaitRelease() && System.currentTimeMillis() - down > HELD_MS) onLetGo()
                        },
                    )
                },
    ) {
        val label =
            when (state) {
                VoiceState.Listening -> R.string.voice_listening
                VoiceState.Working -> R.string.voice_working
                else -> R.string.voice_speak
            }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(label))
        }
    }
}

/** What went wrong, or what was heard with the unsure words marked. */
@Composable
private fun Said(state: VoiceState) {
    val announced = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when (state) {
        is VoiceState.Problem -> {
            Text(stringResource(state.message), announced, color = MaterialTheme.colorScheme.error)
        }

        is VoiceState.Heard -> {
            if (state.unsure.isNotEmpty()) {
                val mark = SpanStyle(color = MaterialTheme.colorScheme.error, textDecoration = TextDecoration.Underline)
                val check = stringResource(R.string.voice_check)
                Text(
                    buildAnnotatedString {
                        append(check)
                        append(' ')
                        var from = 0
                        state.unsure.forEach { word ->
                            val at = state.text.indexOf(word, from)
                            if (at < 0) return@forEach
                            append(state.text.substring(from, at))
                            pushStyle(mark)
                            append(word)
                            pop()
                            from = at + word.length
                        }
                        append(state.text.substring(from))
                    },
                    announced,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        else -> {}
    }
}
