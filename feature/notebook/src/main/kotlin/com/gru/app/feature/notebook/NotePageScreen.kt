package com.gru.app.feature.notebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.ui.common.CountsAsStudy
import com.gru.app.ui.common.Space

/** One page of a notebook. Typing is saved as it happens; there is no save button. */
@Composable
fun NotePageScreen(
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    viewModel: NotePageViewModel = hiltViewModel(),
    actions: @Composable () -> Unit = {},
) {
    CountsAsStudy()
    val open by viewModel.open.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.openFile.collect(onOpenFile) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.words.saveNow() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.words.saveNow() }
    val drawing by viewModel.drawings.open.collectAsStateWithLifecycle()
    val saveFailed by viewModel.drawings.saveFailed.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        drawing?.let {
            Box(Modifier.safeDrawingPadding()) { InkScreen(it, saveFailed, viewModel.drawings::close) }
            return@Surface
        }
        Column(
            Modifier.safeDrawingPadding().imePadding().padding(horizontal = Space.small),
            verticalArrangement = Arrangement.spacedBy(Space.small),
        ) {
            val page = open.page
            Bar(open, viewModel, onBack, actions)
            if (page != null) {
                Sheet(page, open, viewModel, Modifier.weight(1f))
                Turner(open, viewModel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Bar(
    open: OpenPage,
    viewModel: NotePageViewModel,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
) {
    FlowRow(Modifier.fillMaxWidth()) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.notes_back)) }
        open.page?.let { PageMenu(open, it, viewModel) }
        actions()
    }
}

/** Turning the pages, below them as with a book. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Turner(
    open: OpenPage,
    viewModel: NotePageViewModel,
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = { viewModel.go(open.number - 1) }, enabled = open.number > 1) {
            Text(stringResource(R.string.note_previous))
        }
        Text(stringResource(R.string.note_page, open.number, open.count), Modifier.padding(vertical = 14.dp))
        TextButton(onClick = { viewModel.go(open.number + 1) }, enabled = open.number < open.count) {
            Text(stringResource(R.string.note_next))
        }
        TextButton(onClick = viewModel::addPage) { Text(stringResource(R.string.note_add_page)) }
    }
}
