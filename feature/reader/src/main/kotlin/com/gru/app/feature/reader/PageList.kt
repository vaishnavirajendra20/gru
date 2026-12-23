package com.gru.app.feature.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.drop

// Yellow that leaves the black text under it readable.
private val HIGHLIGHT = Color(0x66FFD54F)

// The shape of an A4 page, used until the page itself has been drawn.
private const val A4 = 0.707f

// The marked line is scrolled to a third of the way down.
private const val LEAD = 3

@Composable
internal fun PageList(
    viewModel: ReaderViewModel,
    modifier: Modifier = Modifier,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val mark by viewModel.mark.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    // The tap already scrolled to, so that turning the device keeps the student's place.
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val current = mark
    LaunchedEffect(current, file.pageCount, width) {
        val ready = file.pageCount > 0 && width > 0
        if (!ready || current == null) return@LaunchedEffect
        if (current.searching || current.request == shown) return@LaunchedEffect
        list.scrollToItem(current.page - 1)
        val page = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == current.page - 1 }
        val top = current.boxes.firstOrNull()?.top
        if (page != null && top != null) list.scrollToItem(current.page - 1, (page.size * top - height / LEAD).toInt().coerceAtLeast(0))
        shown = current.request
    }
    // The first value is where the list starts, not somewhere the student went.
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.drop(1).collect { viewModel.seen(it + 1) } }
    Column(
        modifier =
            modifier.onSizeChanged {
                width = it.width
                height = it.height
            },
    ) {
        when {
            file.opening -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            file.pageCount == 0 -> Text(stringResource(R.string.reader_cannot_open), Modifier.padding(24.dp))
        }
        if (current != null && current.unmarked) {
            Text(
                stringResource(R.string.reader_passage_not_marked, current.page),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(8.dp),
            )
        }
        LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(file.pageCount) { index ->
                Page(viewModel, index, width, current?.takeIf { it.page == index + 1 }, index + 1 in file.doubtful)
            }
        }
    }
}

@Composable
private fun Page(
    viewModel: ReaderViewModel,
    index: Int,
    width: Int,
    mark: Mark?,
    doubtful: Boolean,
) {
    // Pages that scroll out of view are forgotten, so memory holds only the few on screen.
    val bitmap by produceState<Bitmap?>(null, index, width) { value = viewModel.render(index, width) }
    val label = stringResource(if (doubtful) R.string.reader_page_doubtful else R.string.reader_page, index + 1)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
        val drawn = bitmap
        Box(Modifier.fillMaxWidth().aspectRatio(drawn?.let { it.width.toFloat() / it.height } ?: A4)) {
            if (drawn == null) {
                Box(Modifier.align(Alignment.Center)) { CircularProgressIndicator() }
            } else {
                Image(drawn.asImageBitmap(), label, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                Canvas(Modifier.matchParentSize()) {
                    mark?.boxes?.forEach {
                        drawRect(
                            HIGHLIGHT,
                            Offset(it.left * size.width, it.top * size.height),
                            Size((it.right - it.left) * size.width, (it.bottom - it.top) * size.height),
                        )
                    }
                }
            }
        }
    }
}

/** A passage was looked for on the page and not found. */
private val Mark.unmarked: Boolean get() = !jump && !searching && boxes.isEmpty()
