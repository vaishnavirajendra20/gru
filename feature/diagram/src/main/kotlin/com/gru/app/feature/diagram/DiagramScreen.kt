package com.gru.app.feature.diagram

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.diagram.DiagramJson
import com.gru.app.core.diagram.Edits
import com.gru.app.core.diagram.layout
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.Point
import java.io.ByteArrayOutputStream

/** One diagram: drawn, or as a list for a screen reader. */
@Composable
fun DiagramScreen(
    onBack: () -> Unit,
    onOpenSource: (DiagramSource) -> Unit,
    leftOut: Int = 0,
    viewModel: DiagramViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val diagram = state.diagram ?: return
    var asList by rememberSaveable { mutableStateOf(false) }
    // A dragged box is shown where the finger is, and changed when it lifts.
    var dragged by remember { mutableStateOf<Pair<String, Point>?>(null) }
    val shown = dragged?.let { (id, to) -> Edits.move(diagram, id, to) } ?: diagram
    val boxes = remember(shown) { layout(shown) }
    val context = LocalContext.current
    val palette = palette(MaterialTheme.colorScheme)
    val square = diagram.type == DiagramType.FLOWCHART || diagram.type == DiagramType.TIMELINE
    val painter = remember(palette, square) { Painter(palette, square) { edge -> linkWords(edge, context::getString) } }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.diagram_back)) }
            Text(diagram.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
        Toolbar(state, diagram, boxes, painter, palette, viewModel, asList) { asList = !asList }
        Notices(state.message, leftOut)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (asList) {
                NodeList(diagram, viewModel::pick)
            } else if (diagram.type == DiagramType.COMPARISON) {
                ComparisonTable(diagram, viewModel::pick)
            } else {
                DiagramCanvas(shown, boxes, painter, state.picked, viewModel::pick, onDrag = { id, to, done ->
                    if (done) {
                        dragged = null
                        viewModel.change { Edits.move(it, id, to) }
                    } else {
                        dragged = id to to
                    }
                })
            }
        }
        diagram.nodes.find { it.id == state.picked }?.let { node ->
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                NodeDetails(
                    diagram,
                    node,
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    viewModel,
                    onOpenSource,
                )
            }
        }
    }
}

internal fun palette(colors: ColorScheme) =
    Palette(
        colors.background.toArgb(),
        colors.surfaceVariant.toArgb(),
        colors.primaryContainer.toArgb(),
        colors.onSurface.toArgb(),
        colors.outline.toArgb(),
        colors.primary.toArgb(),
    )

@Composable
private fun Notices(
    message: Int?,
    leftOut: Int,
) {
    message?.let { Text(stringResource(it), Modifier.padding(horizontal = 16.dp)) }
    if (leftOut > 0) Text(stringResource(R.string.diagrams_left_out, leftOut), Modifier.padding(horizontal = 16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Toolbar(
    state: OpenDiagram,
    diagram: Diagram,
    boxes: List<com.gru.app.core.diagram.Box>,
    painter: Painter,
    palette: Palette,
    viewModel: DiagramViewModel,
    asList: Boolean,
    onToggle: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onToggle) {
            Text(stringResource(if (asList) R.string.diagram_picture else R.string.diagram_list))
        }
        Copies(diagram, painter, palette, viewModel)
        TextButton(enabled = state.canUndo, onClick = viewModel::undo) { Text(stringResource(R.string.diagram_undo)) }
        TextButton(enabled = state.canRedo, onClick = viewModel::redo) { Text(stringResource(R.string.diagram_redo)) }
        if (diagram.nodes.any { it.at != null }) {
            TextButton(onClick = { viewModel.change(Edits::tidy) }) { Text(stringResource(R.string.diagram_tidy)) }
        }
        KeepInNotebook(viewModel) {
            ByteArrayOutputStream().also { writePng(picture(painter, palette.background, diagram, boxes), it) }.toByteArray()
        }
    }
}

@Composable
private fun Copies(
    diagram: Diagram,
    painter: Painter,
    palette: Palette,
    viewModel: DiagramViewModel,
) {
    var open by remember { mutableStateOf(false) }
    val resolver = LocalContext.current.contentResolver
    val name = diagram.title.replace(Regex("[^A-Za-z0-9 _-]"), "").ifBlank { "diagram" }
    val png =
        rememberLauncherForActivityResult(CreateDocument("image/png")) { uri ->
            if (uri != null) {
                viewModel.export({ resolver.openOutputStream(uri) }) {
                    writePng(picture(painter, palette.background, diagram, layout(diagram)), it)
                }
            }
        }
    val pdf =
        rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
            if (uri != null) viewModel.export({ resolver.openOutputStream(uri) }) { writePdf(painter, diagram, layout(diagram), it) }
        }
    val json =
        rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
            if (uri != null) {
                viewModel.export({ resolver.openOutputStream(uri) }) { it.write(DiagramJson.write(diagram).toByteArray()) }
            }
        }
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.diagram_share)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                R.string.diagram_save_png to { png.launch("$name.png") },
                R.string.diagram_save_pdf to { pdf.launch("$name.pdf") },
                R.string.diagram_save_json to { json.launch("$name.json") },
            ).forEach { (label, start) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        open = false
                        start()
                    },
                )
            }
        }
    }
}

@Composable
private fun KeepInNotebook(
    viewModel: DiagramViewModel,
    picture: () -> ByteArray,
) {
    var open by remember { mutableStateOf(false) }
    val notebooks by remember { viewModel.notebooks() }.collectAsStateWithLifecycle(emptyList())
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.diagram_to_notebook)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (notebooks.isEmpty()) {
                DropdownMenuItem(text = { Text(stringResource(R.string.diagram_no_notebook)) }, onClick = { open = false })
            }
            notebooks.forEach { notebook ->
                DropdownMenuItem(
                    text = { Text(notebook.name) },
                    onClick = {
                        open = false
                        viewModel.keep(notebook.id, picture())
                    },
                )
            }
        }
    }
}
