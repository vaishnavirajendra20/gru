package com.gru.app.feature.diagram

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.Origin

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
) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(node.label, style = MaterialTheme.typography.titleMedium)
        node.explanation?.takeIf { it != node.label }?.let { Text(it) }
        linkLines(diagram, node, context::getString).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        val edges = diagram.edges.filter { it.from == node.id || it.to == node.id }
        if (node.origin == Origin.AI_INFERENCE || edges.any { it.origin == Origin.AI_INFERENCE }) {
            Text(stringResource(R.string.diagram_app_reading), color = MaterialTheme.colorScheme.tertiary)
        }
        if (node.origin == Origin.STUDENT) Text(stringResource(R.string.diagram_yours))
        (node.sources + edges.flatMap { it.sources }).distinct().forEach { source ->
            Text(stringResource(R.string.diagram_from_file, source.page), style = MaterialTheme.typography.labelMedium)
            Text("“${source.quote}”", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onOpenSource(source) }) { Text(stringResource(R.string.diagram_open_source)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (diagram.edges.any { it.from == node.id }) {
                TextButton(onClick = {
                    viewModel.change { before -> before.collapsing(node.id) }
                }) { Text(stringResource(if (node.collapsed) R.string.diagram_expand else R.string.diagram_collapse)) }
            }
            TextButton(onClick = { viewModel.pick(null) }) { Text(stringResource(R.string.diagram_close)) }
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
