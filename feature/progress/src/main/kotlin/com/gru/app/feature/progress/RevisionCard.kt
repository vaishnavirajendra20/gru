package com.gru.app.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.learning.Grade
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.RevisionKind
import com.gru.app.ui.common.GruButton
import com.gru.app.ui.common.GruCard
import com.gru.app.ui.common.GruOutlinedButton

/** One thing to recall: think first, then look, then say how it went. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RevisionCard(
    item: RevisionItem,
    shown: Boolean,
    model: RevisionViewModel,
) {
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    GruCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (item.kind == RevisionKind.CONCEPT) Text(stringResource(R.string.revision_what_is))
            Text(item.front, style = MaterialTheme.typography.titleLarge)
            if (shown) {
                Text(item.back)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GruOutlinedButton(onClick = { model.grade(item, Grade.AGAIN) }) {
                        Text(stringResource(R.string.revision_again))
                    }
                    GruOutlinedButton(onClick = { model.grade(item, Grade.HARD) }) {
                        Text(stringResource(R.string.revision_hard))
                    }
                    GruButton(onClick = { model.grade(item, Grade.GOOD) }) { Text(stringResource(R.string.revision_good)) }
                }
            } else {
                GruButton(onClick = model::show) { Text(stringResource(R.string.revision_show)) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { model.putOff(item) }) { Text(stringResource(R.string.revision_later)) }
                TextButton(onClick = { model.dismiss(item) }) { Text(stringResource(R.string.revision_dismiss)) }
                TextButton(onClick = { editing = true }) { Text(stringResource(R.string.revision_edit)) }
            }
        }
    }
    if (editing) {
        Rewrite(item, { editing = false }) { front, back ->
            model.rewrite(item, front, back)
            editing = false
        }
    }
}

@Composable
private fun Rewrite(
    item: RevisionItem,
    onClose: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var front by rememberSaveable { mutableStateOf(item.front) }
    var back by rememberSaveable { mutableStateOf(item.back) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.revision_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(front, { front = it }, label = { Text(stringResource(R.string.revision_front)) })
                OutlinedTextField(back, { back = it }, label = { Text(stringResource(R.string.revision_back)) })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(front, back) }) { Text(stringResource(R.string.revision_save)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.revision_cancel)) } },
    )
}
