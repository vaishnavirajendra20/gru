package com.gru.app.feature.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.PageBox
import com.gru.app.core.model.StudyAction
import kotlinx.coroutines.flow.drop

// The marked line is scrolled to a third of the way down.
private const val LEAD = 3

// Pages are never drawn wider than this before tiles take over.
private const val MOST_BASE = 2048

/** The pages of the open file, one below another or one at a time (plan T4.3.1). */
@Composable
internal fun PageList(
    viewModel: ReaderViewModel,
    paged: Boolean,
    modifier: Modifier = Modifier,
    onStudy: (StudyAction) -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val mark by viewModel.mark.collectAsStateWithLifecycle()
    var zoom by rememberSaveable { mutableFloatStateOf(MIN_ZOOM) }
    // The tap already scrolled to, so that turning the device keeps the student's place.
    var shown by rememberSaveable { mutableIntStateOf(0) }
    // Where the selected words are in the window, and where the reading area is.
    var words by remember { mutableStateOf<Rect?>(null) }
    var area by remember { mutableStateOf(Offset.Zero) }
    val selection by viewModel.selection.state.collectAsStateWithLifecycle()
    if (selection == null) words = null
    Column(modifier = modifier) {
        when {
            file.opening -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            file.pageCount == 0 -> Text(stringResource(R.string.reader_cannot_open), Modifier.padding(24.dp))
        }
        mark?.takeIf { it.unmarked }?.let {
            Text(
                stringResource(R.string.reader_passage_not_marked, it.page),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(8.dp),
            )
        }
        val reading =
            Modifier
                .weight(1f)
                .clipToBounds()
                .onGloballyPositioned { area = it.positionInWindow() }
                .pinchToZoom { zoom = (zoom * it).coerceIn(MIN_ZOOM, MAX_ZOOM) }
        BoxWithConstraints(reading) {
            if (file.pageCount == 0) return@BoxWithConstraints
            val density = LocalDensity.current
            val view =
                View(
                    width = constraints.maxWidth,
                    height = constraints.maxHeight,
                    zoom = zoom,
                    target = mark?.takeIf { !it.searching && it.request != shown },
                    onWords = { words = it },
                )
            val toggle = { zoom = if (zoom > MIN_ZOOM) MIN_ZOOM else TAP_ZOOM }
            val wide = with(density) { view.contentWidth.toDp() }
            if (paged) {
                OnePage(viewModel, view, Modifier.width(wide), toggle) { shown = it }
            } else {
                Continuous(viewModel, view, Modifier.width(wide), toggle) { shown = it }
            }
            SelectionOverlay(viewModel, { words?.translate(-area) }, onStudy)
        }
    }
}

/** The size of the reading area and the jump still to be made. */
private data class View(
    val width: Int,
    val height: Int,
    val zoom: Float,
    val target: Mark?,
    /** Told where in the window the selected words are. */
    val onWords: (Rect) -> Unit,
) {
    val contentWidth: Int get() = (width * zoom).toInt()
}

@Composable
private fun Continuous(
    viewModel: ReaderViewModel,
    view: View,
    modifier: Modifier,
    onDoubleTap: () -> Unit,
    onShown: (Int) -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val start = viewModel.place.current
    val list = rememberLazyListState(start.page - 1)
    // Zooming, turning the device and changing mode all keep what is at the top of the screen.
    LaunchedEffect(view.contentWidth) { list.show(viewModel, view, viewModel.place.current) }
    LaunchedEffect(view.target) {
        val target = view.target ?: return@LaunchedEffect
        val top = target.boxes.firstOrNull()?.top
        list.scrollToItem(target.page - 1)
        if (top != null) list.show(viewModel, view, Place(target.page, top), view.height / LEAD)
        onShown(target.request)
    }
    // The first value is where the list starts, not somewhere the student went.
    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
            .drop(1)
            .collect { (index, offset) ->
                val height =
                    list.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == index }
                        ?.size ?: return@collect
                viewModel.place.move(Place(index + 1, offset.toFloat() / height.coerceAtLeast(1)))
            }
    }
    Box(Modifier.horizontalScroll(rememberScrollState())) {
        LazyColumn(modifier.fillMaxHeight(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(file.pageCount) { PageWithMarks(viewModel, view, it, onDoubleTap) }
        }
    }
}

private suspend fun LazyListState.show(
    viewModel: ReaderViewModel,
    view: View,
    place: Place,
    lead: Int = 0,
) {
    val shape = viewModel.pages.shapes.getOrNull(place.page - 1) ?: return
    val offset = (view.contentWidth * shape * place.scroll - lead).toInt()
    scrollToItem(place.page - 1, offset.coerceAtLeast(0))
}

@Composable
private fun OnePage(
    viewModel: ReaderViewModel,
    view: View,
    modifier: Modifier,
    onDoubleTap: () -> Unit,
    onShown: (Int) -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val pager = rememberPagerState(viewModel.place.current.page - 1) { file.pageCount }
    LaunchedEffect(view.target) {
        val target = view.target ?: return@LaunchedEffect
        pager.scrollToPage(target.page - 1)
        onShown(target.request)
    }
    Follow(viewModel, pager)
    // Zoomed, a drag moves over the page rather than to the next one.
    HorizontalPager(pager, userScrollEnabled = view.zoom == MIN_ZOOM) { index ->
        Box(Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
            Box(modifier) { PageWithMarks(viewModel, view, index, onDoubleTap) }
        }
    }
}

@Composable
private fun Follow(
    viewModel: ReaderViewModel,
    pager: PagerState,
) {
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { viewModel.place.move(Place(it + 1)) }
    }
}

@Composable
private fun PageWithMarks(
    viewModel: ReaderViewModel,
    view: View,
    index: Int,
    onDoubleTap: () -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val mark by viewModel.mark.collectAsStateWithLifecycle()
    val selection by viewModel.selection.state.collectAsStateWithLifecycle()
    val find by viewModel.find.state.collectAsStateWithLifecycle()
    val annotations by viewModel.annotations.all.collectAsStateWithLifecycle()
    val page = index + 1
    val query = find.query.takeIf { find.hits.any { it.page == page } }
    val found by produceState(emptyList<PageBox>(), page, query) {
        value = query?.let { words -> viewModel.pages.text(page).let { text -> text.find(words).flatMap(text::boxes) } }.orEmpty()
    }
    PageView(
        viewModel,
        PageSetup(index, minOf(view.width, MOST_BASE), view.zoom > MIN_ZOOM, page in file.doubtful, view.onWords),
        Overlay(
            marked = mark?.takeIf { it.page == page && it.drawn }?.boxes.orEmpty(),
            found = found,
            selected = selection?.takeIf { it.page == page }?.boxes.orEmpty(),
            // One made on an earlier version and not found in this one has no true place on the page.
            annotations = annotations.filter { it.page == page && it.version == file.version },
        ),
        onDoubleTap,
    )
}

/** A passage was looked for on the page and not found. */
private val Mark.unmarked: Boolean get() = !jump && !searching && boxes.isEmpty()
