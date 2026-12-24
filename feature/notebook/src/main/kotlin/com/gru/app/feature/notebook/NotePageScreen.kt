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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.gru.app.core.model.NotePage

/** One page of a notebook. Typing is saved as it happens; there is no save button. */
@Composable
fun NotePageScreen(
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    viewModel: NotePageViewModel = hiltViewModel(),
    actions: @Composable () -> Unit = {},
) {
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
        Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
            val page = open.page
            Bar(open, viewModel, onBack, actions)
            if (page != null) {
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .paper(page.template)
                        .takesWords(viewModel::drop),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "title-${page.id}") { Title(page, viewModel) }
                    items(open.blocks, key = { it.id }) { Block(it, viewModel) }
                    item(key = "add") { Adding(page.id, viewModel) }
                }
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
        TextButton(onClick = { viewModel.go(open.number - 1) }, enabled = open.number > 1) {
            Text(stringResource(R.string.note_previous))
        }
        Text(stringResource(R.string.note_page, open.number, open.count), Modifier.padding(vertical = 14.dp))
        TextButton(onClick = { viewModel.go(open.number + 1) }, enabled = open.number < open.count) {
            Text(stringResource(R.string.note_next))
        }
        TextButton(onClick = viewModel::addPage, enabled = open.page != null) { Text(stringResource(R.string.note_add_page)) }
        open.page?.let { PageMenu(open, it, viewModel) }
        actions()
    }
}

@Composable
private fun Title(
    page: NotePage,
    viewModel: NotePageViewModel,
) {
    OutlinedTextField(
        viewModel.words.titles[page.id] ?: page.title,
        { viewModel.words.title(page.id, it) },
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.note_title)) },
        singleLine = true,
    )
}
