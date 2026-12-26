package com.gru.app.feature.diagram

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.NodeType

/** Two things side by side, each cell a sentence about one of them with the page it is on. */
@Composable
internal fun ComparisonTable(
    diagram: Diagram,
    onPick: (String) -> Unit,
) {
    val sides = diagram.nodes.filter { it.type != NodeType.ATTRIBUTE }
    Row(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sides.forEach { side ->
            val under =
                diagram.edges
                    .filter { it.from == side.id }
                    .map { it.to }
                    .toSet()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    side.label,
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(side.id) }
                        .padding(8.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                diagram.nodes.filter { it.id in under && it.type == NodeType.ATTRIBUTE }.forEach { cell ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                            .clickable { onPick(cell.id) }
                            .padding(8.dp),
                    ) {
                        Text(cell.explanation ?: cell.label, style = MaterialTheme.typography.bodyMedium)
                        cell.sources.firstOrNull()?.let {
                            Text(stringResource(R.string.diagram_from_file, it.page), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
