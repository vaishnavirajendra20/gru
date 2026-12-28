package com.gru.app.feature.notebook

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.Folder
import com.gru.app.core.model.Notebook
import com.gru.app.ui.common.LETTERING
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.coverOf
import kotlinx.coroutines.launch

private val NARROW = 64.dp
private const val WIDEST = 1.5f
private val BOOK_HEIGHT = 196.dp
private val SPINE_SHAPE = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
private const val BAND = 0.5f
private const val QUARTER_TURN_BACK = -90f

/** Books grow thicker with the text size, so that a spine still holds two lines of a name. */
@Composable
internal fun bookWidth(): Dp = NARROW * LocalDensity.current.fontScale.coerceIn(1f, WIDEST)

/** A hardcover standing with its spine out: tapping opens it, and the dots below hold what else can be done. */
@Composable
internal fun Book(
    notebook: Notebook,
    folders: List<Folder>,
    viewModel: NotebooksViewModel,
    onOpen: () -> Unit,
) {
    Surface(
        Modifier.width(bookWidth()).height(BOOK_HEIGHT).clickable(onClick = onOpen),
        shape = SPINE_SHAPE,
        color = coverOf(notebook.id),
        contentColor = LETTERING,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Band()
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    notebook.name,
                    Modifier.upright().padding(horizontal = Space.small),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Band()
            Options(notebook, folders, viewModel)
        }
    }
}

/** An empty place on the shelf that makes a new notebook there. */
@Composable
internal fun EmptySlot(onNew: () -> Unit) {
    val label = stringResource(R.string.notes_new)
    Surface(
        Modifier
            .width(bookWidth())
            .height(BOOK_HEIGHT)
            .clickable(onClick = onNew)
            .semantics { contentDescription = label },
        shape = SPINE_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("+", style = MaterialTheme.typography.headlineLarge)
        }
    }
}

/** The board the books of one row stand on. */
@Composable
internal fun Plank(books: @Composable () -> Unit) {
    Column {
        Row(
            Modifier.padding(horizontal = Space.small),
            horizontalArrangement = Arrangement.spacedBy(Space.small),
        ) { books() }
        Box(Modifier.fillMaxWidth().height(10.dp).background(WOOD, RoundedCornerShape(3.dp)))
    }
}

/** The stripe stamped across a spine. */
@Composable
private fun Band() {
    Box(
        Modifier
            .padding(vertical = Space.small)
            .fillMaxWidth()
            .height(2.dp)
            .background(LETTERING.copy(alpha = BAND)),
    )
}

/** Turns a line of text to read from the bottom of a spine to the top. */
private fun Modifier.upright() =
    layout { measurable, constraints ->
        val turned =
            measurable.measure(
                Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth),
            )
        layout(turned.height, turned.width) {
            turned.place(-(turned.width - turned.height) / 2, (turned.width - turned.height) / 2)
        }
    }.graphicsLayer { rotationZ = QUARTER_TURN_BACK }

/** Rename, move, export and delete. */
@Composable
private fun Options(
    notebook: Notebook,
    folders: List<Folder>,
    viewModel: NotebooksViewModel,
) {
    var open by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    // Kept outside the menu: the menu is gone by the time the system's file picker answers.
    val pdf = rememberExport(notebook, viewModel.exports, pdf = true)
    val data = rememberExport(notebook, viewModel.exports, pdf = false)
    val label = stringResource(R.string.notes_options, notebook.name)

    fun choose(action: () -> Unit) {
        open = false
        action()
    }
    Box {
        IconButton(onClick = { open = true }, Modifier.size(48.dp).semantics { contentDescription = label }) {
            Text("\u22EE", style = MaterialTheme.typography.titleLarge)
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.notes_rename)) }, { choose { renaming = true } })
            val targets = listOf(null to stringResource(R.string.notes_top)) + folders.map { it.id to it.name }
            targets.filter { it.first != notebook.folderId }.forEach { (id, name) ->
                DropdownMenuItem(
                    { Text(stringResource(R.string.notes_move_to, name)) },
                    { choose { viewModel.change(notebook.copy(folderId = id)) } },
                )
            }
            DropdownMenuItem({ Text(stringResource(R.string.notes_export_pdf)) }, { choose(pdf) })
            DropdownMenuItem({ Text(stringResource(R.string.notes_export_data)) }, { choose(data) })
            DropdownMenuItem({ Text(stringResource(R.string.notes_delete)) }, { choose { deleting = true } })
        }
    }
    if (renaming) {
        NameDialog(stringResource(R.string.notes_rename), notebook.name, { viewModel.change(notebook.copy(name = it)) }) {
            renaming = false
        }
    }
    if (deleting) {
        ConfirmDelete(stringResource(R.string.notes_delete_notebook, notebook.name), { viewModel.delete(notebook) }) { deleting = false }
    }
}

/** Asks the system where to save, then writes the notebook there. */
@Composable
private fun rememberExport(
    notebook: Notebook,
    exports: NotebookExports,
    pdf: Boolean,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val type = if (pdf) "application/pdf" else "application/zip"
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(type)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val done = exports.write(notebook, uri, pdf)
                val message = if (done) R.string.notes_exported else R.string.notes_export_failed
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    return { launcher.launch(notebook.name + if (pdf) ".pdf" else ".zip") }
}
