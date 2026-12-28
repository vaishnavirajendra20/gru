package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.Latex
import com.gru.app.core.model.NoteBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SHOWN_PIXELS = 1600

/** One part of a page. What the student did not write is in a titled box and cannot be typed into (plan T4.6.2). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Block(
    block: NoteBlock,
    viewModel: NotePageViewModel,
) {
    Column(Modifier.fillMaxWidth()) {
        when (block.kind) {
            BlockKind.TEXT -> {
                PaperText(
                    viewModel.words.blocks[block.id] ?: block.text,
                    { viewModel.words.block(block.id, it) },
                    stringResource(R.string.note_text),
                    MaterialTheme.typography.bodyLarge,
                )
            }

            BlockKind.IMAGE -> {
                Picture(block, viewModel)
            }

            BlockKind.EXCERPT -> {
                Copied(R.string.note_excerpt, block.text)
            }

            BlockKind.AI -> {
                Copied(R.string.note_ai, block.text)
            }

            BlockKind.INK -> {
                Handwriting(block, viewModel)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Source(block, viewModel)
            TextButton(onClick = { viewModel.act { viewModel.content.remove(block) } }) {
                Text(stringResource(R.string.note_remove_block))
            }
        }
    }
}

@Composable
private fun Copied(
    heading: Int,
    text: String,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(heading), style = MaterialTheme.typography.labelMedium)
            SelectionContainer { Text(Latex.readable(text)) }
        }
    }
}

@Composable
private fun Source(
    block: NoteBlock,
    viewModel: NotePageViewModel,
) {
    val link = block.link ?: return
    val titles by viewModel.titles.collectAsStateWithLifecycle()
    TextButton(onClick = { viewModel.follow(link) }, enabled = link.documentId != null) {
        Text(LocalResources.current.sourceLabel(link, titles))
    }
}

@Composable
private fun Picture(
    block: NoteBlock,
    viewModel: NotePageViewModel,
) {
    val name = block.image ?: return
    val read by produceState<Result<Bitmap?>?>(null, name) {
        value = withContext(Dispatchers.IO) { runCatching { decode(viewModel.content.picture(name), SHOWN_PIXELS) } }
    }
    val bitmap = read?.getOrNull()
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), stringResource(R.string.note_picture), Modifier.fillMaxWidth().heightIn(max = 480.dp))
    } else if (read != null) {
        Text(stringResource(R.string.note_picture_missing))
    }
}

/** A drawing as it is on the page; tapping it opens it to be written on. */
@Composable
private fun Handwriting(
    block: NoteBlock,
    viewModel: NotePageViewModel,
) {
    val name = block.image ?: return
    val scope = rememberCoroutineScope()
    val read by produceState<Result<InkSheet?>?>(null, name) { value = runCatching { viewModel.drawings.read(name) } }
    val sheet = read?.getOrNull()
    if (sheet != null) {
        val height = usedHeight(sheet)
        val description = stringResource(R.string.note_drawing)
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(InkSheet.WIDTH / height)
                .background(Color.White)
                .clipToBounds()
                .clickable(onClickLabel = stringResource(R.string.ink_draw)) {
                    scope.launch { viewModel.drawings.start(block, !hasStylus()) }
                }.semantics { contentDescription = description },
        ) {
            val scale = size.width / InkSheet.WIDTH
            withTransform({ scale(scale, scale, Offset.Zero) }) {
                drawIntoCanvas { it.nativeCanvas.drawInk(sheet.strokes) }
            }
        }
        TextButton(onClick = { scope.launch { viewModel.drawings.start(block, !hasStylus()) } }) {
            Text(stringResource(R.string.ink_draw))
        }
    } else if (read != null) {
        Text(stringResource(R.string.note_drawing_missing))
    }
}

@Composable
internal fun Adding(
    pageId: String,
    viewModel: NotePageViewModel,
) {
    val context = LocalContext.current
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            viewModel.act {
                if (!viewModel.content.addPicture(pageId) { context.contentResolver.openInputStream(uri) }) {
                    Toast.makeText(context, R.string.note_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    // Filled with the colour of the paper, so that the ruling does not run through the words.
    val paper =
        ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.primary,
        )
    val edge = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    FlowRow(
        Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            shape = MaterialTheme.shapes.small,
            colors = paper,
            border = edge,
            onClick = { viewModel.act { viewModel.content.addText(pageId) } },
        ) {
            Text(stringResource(R.string.note_add_text))
        }
        OutlinedButton(shape = MaterialTheme.shapes.small, colors = paper, border = edge, onClick = {
            viewModel.act {
                if (!viewModel.drawings.add(pageId, !hasStylus())) {
                    Toast.makeText(context, R.string.note_drawing_no_room, Toast.LENGTH_LONG).show()
                }
            }
        }) {
            Text(stringResource(R.string.note_add_drawing))
        }
        OutlinedButton(shape = MaterialTheme.shapes.small, colors = paper, border = edge, onClick = {
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(stringResource(R.string.note_add_image)) }
    }
}
