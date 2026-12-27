package com.gru.app.feature.diagram

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.stringResource
import com.gru.app.core.diagram.usualRelation
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.Relation

@Composable
private fun Ask(
    title: Int,
    ready: Boolean,
    onClose: () -> Unit,
    onDone: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = {
            TextButton(enabled = ready, onClick = {
                onDone()
                onClose()
            }) { Text(stringResource(R.string.diagram_done)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.diagrams_cancel)) } },
    )
}

/** Asks for the words of a box. */
@Composable
internal fun Words(
    title: Int,
    start: String,
    onClose: () -> Unit,
    onDone: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(start) }
    Ask(title, text.isNotBlank(), onClose, { onDone(text) }) {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Choice(
    label: String,
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onChoose), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = chosen, onClick = onChoose)
        Text(label)
    }
}

@Composable
private fun Kinds(
    chosen: Relation,
    onChoose: (Relation) -> Unit,
) {
    Relation.entries.forEach { Choice(stringResource(it.nameRes()), chosen == it) { onChoose(it) } }
}

/** Asks which box to link to and how. */
@Composable
internal fun LinkTo(
    diagram: Diagram,
    node: DiagramNode,
    onClose: () -> Unit,
    onDone: (String, Relation) -> Unit,
) {
    var to by remember { mutableStateOf<String?>(null) }
    var relation by rememberSaveable { mutableStateOf(usualRelation(diagram.type)) }
    Ask(R.string.diagram_link_to, to != null, onClose, { to?.let { onDone(it, relation) } }) {
        diagram.nodes.filter { it.id != node.id }.forEach { Choice(it.label, to == it.id) { to = it.id } }
        Text(stringResource(R.string.diagram_how))
        Kinds(relation) { relation = it }
    }
}

/** Changes a link's kind, or gives it words of the student's own. */
@Composable
internal fun Relink(
    edge: DiagramEdge,
    onClose: () -> Unit,
    onDone: (Relation, String) -> Unit,
) {
    var relation by rememberSaveable { mutableStateOf(edge.relation) }
    var label by rememberSaveable { mutableStateOf(edge.label) }
    Ask(R.string.diagram_change, true, onClose, { onDone(relation, label) }) {
        OutlinedTextField(label, { label = it }, label = { Text(stringResource(R.string.diagram_link_words)) })
        Kinds(relation) { relation = it }
    }
}
