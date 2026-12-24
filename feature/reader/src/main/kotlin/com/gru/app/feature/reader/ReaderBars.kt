package com.gru.app.feature.reader

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
internal fun FindBar(viewModel: ReaderViewModel) {
    val state by viewModel.find.state.collectAsStateWithLifecycle()
    if (!state.open) return
    var typed by rememberSaveable(state.query) { mutableStateOf(state.query) }
    val search = { viewModel.find.search(typed, viewModel.place.current.page) }
    val field = remember { FocusRequester() }
    // Opening the bar is asking to type; a search that came from the library already has its words.
    LaunchedEffect(Unit) { if (state.query.isEmpty()) field.requestFocus() }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text(stringResource(R.string.reader_find_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            modifier = Modifier.weight(1f).focusRequester(field),
        )
        if (typed != state.query || state.query.isEmpty()) {
            TextButton(onClick = { search() }, enabled = typed.isNotBlank()) { Text(stringResource(R.string.reader_find_go)) }
        } else {
            val count = state.hits.size
            Text(
                if (count == 0) {
                    stringResource(R.string.reader_find_none)
                } else {
                    stringResource(R.string.reader_find_position, state.at + 1, count)
                },
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            TextButton(onClick = { viewModel.find.step(-1) }, enabled = count > 1) { Text(stringResource(R.string.reader_find_previous)) }
            TextButton(onClick = { viewModel.find.step(1) }, enabled = count > 1) { Text(stringResource(R.string.reader_find_next)) }
        }
        TextButton(onClick = viewModel.find::close) { Text(stringResource(R.string.reader_close)) }
    }
}
