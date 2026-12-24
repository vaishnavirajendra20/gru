package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.NoteBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SHOWN_PIXELS = 1600

/** One part of a page. What the student did not write is in a titled box and cannot be typed into (plan T4.6.2). */
@Composable
internal fun Block(
    block: NoteBlock,
    viewModel: NotePageViewModel,
) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth()) {
        when (block.kind) {
            BlockKind.TEXT -> {
                OutlinedTextField(
                    viewModel.words.blocks[block.id] ?: block.text,
                    { viewModel.words.block(block.id, it) },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.note_text)) },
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
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Source(block, viewModel)
            TextButton(onClick = { scope.launch { viewModel.content.remove(block) } }) {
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
            SelectionContainer { Text(text) }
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

@Composable
internal fun Adding(
    pageId: String,
    viewModel: NotePageViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                if (!viewModel.content.addPicture(pageId) { context.contentResolver.openInputStream(uri) }) {
                    Toast.makeText(context, R.string.note_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { scope.launch { viewModel.content.addText(pageId) } }) {
            Text(stringResource(R.string.note_add_text))
        }
        OutlinedButton(onClick = {
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text(stringResource(R.string.note_add_image)) }
    }
}
