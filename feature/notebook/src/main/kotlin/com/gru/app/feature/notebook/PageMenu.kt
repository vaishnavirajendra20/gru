package com.gru.app.feature.notebook

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.gru.app.core.model.NotePage
import com.gru.app.core.model.NoteSnapshot
import com.gru.app.core.model.PageTemplate
import kotlinx.coroutines.launch
import java.util.Date

private val PageTemplate.label
    get() =
        when (this) {
            PageTemplate.BLANK -> R.string.note_template_blank
            PageTemplate.LINED -> R.string.note_template_lined
            PageTemplate.GRID -> R.string.note_template_grid
        }

/** The paper, earlier versions and removal of the page. */
@Composable
internal fun PageMenu(
    open: OpenPage,
    page: NotePage,
    viewModel: NotePageViewModel,
) {
    var menu by remember { mutableStateOf(false) }
    var versions by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { menu = true }) { Text(stringResource(R.string.note_more)) }
        DropdownMenu(menu, { menu = false }) {
            PageTemplate.entries.forEach { template ->
                DropdownMenuItem({ Text(stringResource(template.label)) }, {
                    menu = false
                    viewModel.change(page.copy(template = template))
                })
            }
            DropdownMenuItem({ Text(stringResource(R.string.note_versions)) }, {
                menu = false
                versions = true
            })
            DropdownMenuItem(
                { Text(stringResource(R.string.note_delete_page)) },
                {
                    menu = false
                    deleting = true
                },
                enabled = open.count > 1,
            )
        }
    }
    if (versions) Versions(page.id, viewModel) { versions = false }
    if (deleting) ConfirmDelete(stringResource(R.string.notes_delete_page), viewModel::deletePage) { deleting = false }
}

@Composable
private fun Versions(
    pageId: String,
    viewModel: NotePageViewModel,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val kept by produceState<List<NoteSnapshot>?>(null, pageId) { value = viewModel.content.versions(pageId) }
    val format = DateFormat.getTimeFormat(LocalContext.current)
    val date = DateFormat.getMediumDateFormat(LocalContext.current)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.note_versions)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (kept?.isEmpty() == true) Text(stringResource(R.string.note_no_versions))
                kept.orEmpty().forEach { version ->
                    val at = Date(version.takenAt)
                    val words =
                        version.blocks
                            .firstOrNull { it.text.isNotBlank() }
                            ?.text
                            .orEmpty()
                    TextButton(onClick = {
                        scope.launch {
                            viewModel.words.settle()
                            viewModel.content.restore(pageId, version)
                            onClose()
                        }
                    }) {
                        Text(stringResource(R.string.note_version, "${date.format(at)} ${format.format(at)}", words.take(PREVIEW)))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.notes_cancel)) } },
    )
}

private const val PREVIEW = 60
