package com.gru.app.feature.diagram

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.diagram.Edits
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.Origin
import com.gru.app.core.voice.VoiceCommand
import com.gru.app.core.voice.VoiceCommands

/** The links of a node as sentences: "Proton is part of Nucleus". */
internal fun linkLines(
    diagram: Diagram,
    node: DiagramNode,
    text: (Int) -> String,
): List<String> {
    val names = diagram.nodes.associate { it.id to it.label }
    return diagram.edges.filter { it.from == node.id || it.to == node.id }.map { edge ->
        val words = edge.label.ifEmpty { text(edge.relation.nameRes()) }
        "${names[edge.from]} $words ${names[edge.to]}"
    }
}

/** What a node says, where it was read, and what can be done with it. */
@Composable
internal fun NodeDetails(
    diagram: Diagram,
    node: DiagramNode,
    modifier: Modifier,
    viewModel: DiagramViewModel,
    onOpenSource: (DiagramSource) -> Unit,
    tutor: BoxTutorViewModel = hiltViewModel(),
) {
    val edges = diagram.edges.filter { it.from == node.id || it.to == node.id }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(node.label, style = MaterialTheme.typography.titleMedium)
        node.explanation?.takeIf { it != node.label }?.let { Text(it) }
        if (node.origin == Origin.AI_INFERENCE || edges.any { it.origin == Origin.AI_INFERENCE }) {
            Text(stringResource(R.string.diagram_app_reading), color = MaterialTheme.colorScheme.tertiary)
        }
        if (node.origin == Origin.STUDENT) Text(stringResource(R.string.diagram_yours))
        Actions(diagram, node, viewModel)
        AskTutor(diagram, node, tutor)
        Links(diagram, edges, viewModel)
        (node.sources + edges.flatMap { it.sources }).distinct().forEach { source ->
            Text(stringResource(R.string.diagram_from_file, source.page), style = MaterialTheme.typography.labelMedium)
            Text("“${source.quote}”", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onOpenSource(source) }) { Text(stringResource(R.string.diagram_open_source)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(
    diagram: Diagram,
    node: DiagramNode,
    viewModel: DiagramViewModel,
) {
    var doing by remember(node.id) { mutableStateOf<Doing?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Small(R.string.diagram_rename) { doing = Doing.RENAME }
        Small(R.string.diagram_add_under) { doing = Doing.ADD }
        Small(R.string.diagram_link_to) { doing = Doing.LINK }
        Small(R.string.diagram_remove) { viewModel.change { Edits.remove(it, node.id) } }
        if (diagram.edges.any { it.from == node.id }) {
            Small(if (node.collapsed) R.string.diagram_expand else R.string.diagram_collapse) {
                viewModel.change { it.collapsing(node.id) }
            }
        }
        Small(R.string.diagram_close) { viewModel.pick(null) }
    }
    when (doing) {
        Doing.RENAME -> {
            Words(R.string.diagram_rename, node.label, { doing = null }) { text ->
                viewModel.change { Edits.rename(it, node.id, text) }
            }
        }

        Doing.ADD -> {
            Words(R.string.diagram_add_under, "", { doing = null }) { text ->
                viewModel.change { Edits.add(it, node.id, text, null) }
            }
        }

        Doing.LINK -> {
            LinkTo(diagram, node, { doing = null }) { to, relation ->
                viewModel.change { Edits.connect(it, node.id, to, relation) }
            }
        }

        null -> {}
    }
}

private enum class Doing { RENAME, ADD, LINK }

@Composable
private fun Small(
    label: Int,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick) { Text(stringResource(label)) }
}

/** The tutor's words on this box, asked for only when the student wants them. */
@Composable
private fun AskTutor(
    diagram: Diagram,
    node: DiagramNode,
    tutor: BoxTutorViewModel,
) {
    val context = LocalContext.current
    val answer by tutor.answer.collectAsStateWithLifecycle()
    var question by remember(node.id) { mutableStateOf("") }
    val ask = { asked: String? ->
        val source = node.sources.firstOrNull() ?: diagram.edges.flatMap { it.sources }.firstOrNull()
        val around = linkLines(diagram, node, context::getString) + node.sources.map { it.quote }
        tutor.ask(node.id, node.label, around.joinToString("\n"), diagram.documentId, source?.page ?: 1, asked)
    }
    OutlinedTextField(
        question,
        { question = it },
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.diagram_question)) },
    )
    LocalMic.current { said ->
        when (VoiceCommands.parse(said)) {
            VoiceCommand.EXPLAIN -> ask(null)
            VoiceCommand.STOP -> tutor.stop()
            else -> question = said
        }
    }
    Row {
        Small(R.string.diagram_explain) { ask(null) }
        if (question.isNotBlank()) Small(R.string.diagram_ask) { ask(question) }
    }
    answer?.takeIf { it.node == node.id }?.let { got ->
        val text = got.text
        if (text == null) {
            Text(stringResource(R.string.diagram_thinking))
            Small(R.string.diagrams_cancel) { tutor.stop() }
        } else {
            Text(text.ifEmpty { stringResource(R.string.diagram_no_answer) })
            if (text.isNotEmpty()) LocalSpeaker.current(text, false)
            got.pages.forEach {
                Text(stringResource(R.string.diagram_from_file, it), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Each link in words; the student may change its kind or words, or take it off. */
@Composable
private fun Links(
    diagram: Diagram,
    edges: List<DiagramEdge>,
    viewModel: DiagramViewModel,
) {
    val names = diagram.nodes.associate { it.id to it.label }
    var changing by remember { mutableStateOf<DiagramEdge?>(null) }
    edges.forEach { edge ->
        val words = edge.label.ifEmpty { stringResource(edge.relation.nameRes()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${names[edge.from]} $words ${names[edge.to]}", Modifier.weight(1f))
            Small(R.string.diagram_change) { changing = edge }
            Small(R.string.diagram_unlink) { viewModel.change { Edits.unlink(it, edge.id) } }
        }
    }
    changing?.let { edge ->
        Relink(edge, { changing = null }) { relation, label ->
            viewModel.change { Edits.relink(it, edge.id, relation, label) }
        }
    }
}

/** Every node and its links in words, for reading without the picture. */
@Composable
internal fun NodeList(
    diagram: Diagram,
    onPick: (String) -> Unit,
) {
    val context = LocalContext.current
    LazyColumn {
        items(diagram.nodes, key = { it.id }) { node ->
            Column(Modifier.fillMaxWidth().clickable { onPick(node.id) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(node.label, style = MaterialTheme.typography.titleSmall)
                linkLines(diagram, node, context::getString).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private fun Diagram.collapsing(id: String) = copy(nodes = nodes.map { if (it.id == id) it.copy(collapsed = !it.collapsed) else it })
