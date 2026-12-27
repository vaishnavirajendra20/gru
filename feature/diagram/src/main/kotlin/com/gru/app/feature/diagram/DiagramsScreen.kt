package com.gru.app.feature.diagram

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramType

/** The saved diagrams, and a form for a new one. */
@Composable
fun DiagramsScreen(
    onBack: () -> Unit,
    onOpen: (String, Int) -> Unit,
    viewModel: DiagramsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var doomed by remember { mutableStateOf<Diagram?>(null) }
    LaunchedEffect(viewModel) { viewModel.refresh() }
    LaunchedEffect(viewModel) {
        viewModel.made.collect {
            adding = false
            onOpen(it.id, it.leftOut)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.diagram_back)) }
            Text(stringResource(R.string.diagrams_title), style = MaterialTheme.typography.headlineSmall)
        }
        if (adding) {
            NewDiagram(state, onMake = viewModel::make, onCancel = {
                viewModel.stop()
                adding = false
            })
        } else {
            Button(onClick = { adding = true }) { Text(stringResource(R.string.diagrams_new)) }
            if (state.saved.isEmpty()) Text(stringResource(R.string.diagrams_none))
            state.saved.forEach { diagram ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { onOpen(diagram.id, 0) }.padding(vertical = 8.dp)) {
                        Text(diagram.title, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(diagram.type.nameRes()), style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { doomed = diagram }) { Text(stringResource(R.string.diagrams_delete)) }
                }
            }
        }
    }
    doomed?.let { diagram ->
        AlertDialog(
            onDismissRequest = { doomed = null },
            text = { Text(stringResource(R.string.diagrams_delete_ask, diagram.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(diagram.id)
                    doomed = null
                }) { Text(stringResource(R.string.diagrams_delete)) }
            },
            dismissButton = { TextButton(onClick = { doomed = null }) { Text(stringResource(R.string.diagrams_cancel)) } },
        )
    }
}

@Composable
private fun NewDiagram(
    state: Diagrams,
    onMake: (Wanted) -> Unit,
    onCancel: () -> Unit,
) {
    var file by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf(DiagramType.MIND_MAP) }
    var pages by rememberSaveable { mutableStateOf("" to "") }
    var first by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    var askModel by rememberSaveable { mutableStateOf(false) }
    if (state.files.isEmpty()) Text(stringResource(R.string.diagrams_no_files))
    Text(stringResource(R.string.diagrams_file), style = MaterialTheme.typography.titleSmall)
    state.files.forEach {
        Row(Modifier.fillMaxWidth().clickable { file = it.id }, verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = file == it.id, onClick = { file = it.id })
            Text(it.title)
        }
    }
    Text(stringResource(R.string.diagrams_kind), style = MaterialTheme.typography.titleSmall)
    Kinds(type) { type = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(R.string.diagrams_first_page, pages.first, Modifier.weight(1f)) { pages = it to pages.second }
        Field(R.string.diagrams_last_page, pages.second, Modifier.weight(1f)) { pages = pages.first to it }
    }
    if (type == DiagramType.COMPARISON) {
        Field(R.string.diagrams_first_thing, first, Modifier.fillMaxWidth()) { first = it }
        Field(R.string.diagrams_second_thing, second, Modifier.fillMaxWidth()) { second = it }
    }
    Row(Modifier.fillMaxWidth().clickable { askModel = !askModel }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = askModel, onCheckedChange = { askModel = it })
        Text(stringResource(R.string.diagrams_ask_model))
    }
    if (state.nothing) Text(stringResource(R.string.diagrams_nothing), color = MaterialTheme.colorScheme.error)
    if (state.making) {
        CircularProgressIndicator()
        Text(stringResource(R.string.diagrams_making))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = file != null && !state.making,
            onClick = {
                val both = (first.trim() to second.trim()).takeIf { it.first.isNotEmpty() && it.second.isNotEmpty() }
                val compare = both.takeIf { type == DiagramType.COMPARISON }
                val (from, to) = pages.first.toIntOrNull() to pages.second.toIntOrNull()
                file?.let { onMake(Wanted(it, type, from, to, compare, askModel)) }
            },
        ) { Text(stringResource(R.string.diagrams_make)) }
        TextButton(onClick = onCancel) { Text(stringResource(R.string.diagrams_cancel)) }
    }
}

@Composable
private fun Kinds(
    chosen: DiagramType,
    onChoose: (DiagramType) -> Unit,
) {
    Column {
        DiagramType.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach {
                    FilterChip(selected = chosen == it, onClick = { onChoose(it) }, label = { Text(stringResource(it.nameRes())) })
                }
            }
        }
    }
}

@Composable
private fun Field(
    label: Int,
    value: String,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(value, onChange, modifier, label = { Text(stringResource(label)) }, singleLine = true)
}
