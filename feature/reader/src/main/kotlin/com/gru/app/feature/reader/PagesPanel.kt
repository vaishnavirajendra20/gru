package com.gru.app.feature.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val THUMBNAIL = 96.dp
private const val THUMBNAIL_PIXELS = 200

/** Jumping about: a page number, the bookmarks, small pictures of every page, and how pages are laid out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PagesPanel(
    viewModel: ReaderViewModel,
    paged: Boolean,
    onPaged: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val bookmarks by viewModel.place.bookmarks.collectAsStateWithLifecycle()
    val here = viewModel.place.current.page
    val go = { page: Int ->
        viewModel.goTo(page)
        onClose()
    }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!paged, { onPaged(false) }, { Text(stringResource(R.string.reader_mode_continuous)) })
                    FilterChip(paged, { onPaged(true) }, { Text(stringResource(R.string.reader_mode_paged)) })
                }
                GoTo(file.pageCount, go)
                TextButton(onClick = { viewModel.place.bookmark(here) }) {
                    val label = if (here in bookmarks) R.string.reader_bookmark_remove else R.string.reader_bookmark_add
                    Text(stringResource(label, here))
                }
                if (bookmarks.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bookmarks.forEach { AssistChip({ go(it) }, { Text(stringResource(R.string.reader_bookmark, it)) }) }
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(THUMBNAIL),
                    state = rememberLazyGridState(here - 1),
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(file.pageCount) { Thumbnail(viewModel.pages, it) { go(it + 1) } }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.reader_close)) }
            }
        }
    }
}

@Composable
private fun GoTo(
    pageCount: Int,
    onGo: (Int) -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val page = typed.toIntOrNull()?.takeIf { it in 1..pageCount }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it.filter(Char::isDigit) },
            label = { Text(stringResource(R.string.reader_go_to, pageCount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { page?.let(onGo) }),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { page?.let(onGo) }, enabled = page != null) { Text(stringResource(R.string.reader_go)) }
    }
}

@Composable
private fun Thumbnail(
    pages: ReaderPages,
    index: Int,
    onClick: () -> Unit,
) {
    val bitmap by produceState<Bitmap?>(null, index) { value = pages.picture(index, THUMBNAIL_PIXELS) }
    val label = stringResource(R.string.reader_page, index + 1)
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1 / pages.shapes.getOrElse(index) { ReaderPages.A4_HEIGHT })) {
            bitmap?.let { Image(it.asImageBitmap(), label, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds) }
        }
        Text("${index + 1}", style = MaterialTheme.typography.labelSmall)
    }
}
