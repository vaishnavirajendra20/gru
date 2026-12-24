package com.gru.app.feature.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.PageBox
import kotlinx.coroutines.delay

// Yellow that leaves the black text under it readable; blue for the student's own selection.
private val HIGHLIGHT = Color(0x66FFD54F)
private val SELECTION = Color(0x55448AFF)
private val OTHER_HIT = Color(0x33FFD54F)

// A pinch changes the size on every frame; tiles are drawn once it rests.
private const val REST_MS = 150L
private val UNDERLINE = 2.dp
private val DOT = 3.dp

/** What is drawn over one page. */
internal data class Overlay(
    val marked: List<PageBox> = emptyList(),
    val found: List<PageBox> = emptyList(),
    val selected: List<PageBox> = emptyList(),
    val annotations: List<PageAnnotation> = emptyList(),
)

/** What a page needs to know about how it is shown. [baseWidth] is the width it has without zoom. */
internal data class PageSetup(
    val index: Int,
    val baseWidth: Int,
    val zoomed: Boolean,
    val doubtful: Boolean,
    val onWords: (Rect) -> Unit,
)

@Composable
internal fun PageView(
    viewModel: ReaderViewModel,
    setup: PageSetup,
    overlay: Overlay,
    onDoubleTap: () -> Unit,
) {
    val index = setup.index
    // Drawn at the width of the screen whatever the zoom; the tiles on top make a zoomed page sharp.
    val bitmap by produceState<Bitmap?>(null, index, setup.baseWidth) {
        value = viewModel.pages.picture(index, setup.baseWidth)
    }
    val label = stringResource(if (setup.doubtful) R.string.reader_page_doubtful else R.string.reader_page, index + 1)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
        val shape = viewModel.pages.shapes.getOrElse(index) { ReaderPages.A4_HEIGHT }
        var visible by remember { mutableStateOf(Rect.Zero) }
        var size by remember { mutableStateOf(IntSize.Zero) }
        var origin by remember { mutableStateOf(Offset.Zero) }
        if (overlay.selected.isNotEmpty()) Locate(overlay.selected, { origin to size }, setup.onWords)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1 / shape)
                .onGloballyPositioned {
                    visible = it.boundsInWindow().translate(-it.positionInWindow())
                    size = it.size
                    origin = it.positionInWindow()
                }.readOut(viewModel, index + 1, label, overlay.annotations)
                .selectable(viewModel, index + 1, onDoubleTap),
        ) {
            val drawn = bitmap
            if (drawn == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                Image(drawn.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
                if (setup.zoomed) Tiles(viewModel.pages, index, size, visible, Modifier.matchParentSize())
                Canvas(Modifier.matchParentSize()) {
                    overlay.annotations.forEach { annotate(it) }
                    mark(overlay.found, OTHER_HIT)
                    mark(overlay.marked, HIGHLIGHT)
                    mark(overlay.selected, SELECTION)
                }
            }
        }
    }
}

/**
 * What a screen reader is told about a page: its number and its words, with an action for each thing marked on it
 * (plan T4.9.1). The page itself is only a picture.
 */
@Composable
private fun Modifier.readOut(
    viewModel: ReaderViewModel,
    page: Int,
    label: String,
    annotations: List<PageAnnotation>,
): Modifier {
    val words by produceState("", page) { value = viewModel.pages.text(page).words }
    val resources = LocalResources.current
    return semantics {
        contentDescription = "$label. $words"
        customActions =
            annotations.map { annotation ->
                val about = annotation.note.ifEmpty { annotation.text }
                CustomAccessibilityAction(resources.getString(R.string.reader_open_note, about)) {
                    viewModel.annotations.open(annotation)
                    true
                }
            }
    }
}

private fun DrawScope.mark(
    boxes: List<PageBox>,
    colour: Color,
) = boxes.forEach {
    drawRect(
        colour,
        Offset(it.left * size.width, it.top * size.height),
        Size((it.right - it.left) * size.width, (it.bottom - it.top) * size.height),
    )
}

/** Keeps [onWords] told where the selected words are as the page scrolls and zooms. */
@Composable
private fun Locate(
    boxes: List<PageBox>,
    page: () -> Pair<Offset, IntSize>,
    onWords: (Rect) -> Unit,
) {
    LaunchedEffect(boxes) {
        snapshotFlow(page).collect { (origin, size) ->
            onWords(
                Rect(
                    origin.x + boxes.minOf { it.left } * size.width,
                    origin.y + boxes.minOf { it.top } * size.height,
                    origin.x + boxes.maxOf { it.right } * size.width,
                    origin.y + boxes.maxOf { it.bottom } * size.height,
                ),
            )
        }
    }
}

/** A highlight is washed over, an underline drawn under the line, and a written note has a dot after its words. */
private fun DrawScope.annotate(annotation: PageAnnotation) {
    if (annotation.type == AnnotationType.UNDERLINE) {
        annotation.boxes.forEach {
            val y = it.bottom * size.height
            val from = Offset(it.left * size.width, y)
            drawLine(annotation.colour.ink, from, Offset(it.right * size.width, y), UNDERLINE.toPx())
        }
    } else {
        mark(annotation.boxes, annotation.colour.wash)
    }
    val last = annotation.boxes.lastOrNull() ?: return
    if (annotation.note.isNotEmpty()) {
        drawCircle(annotation.colour.ink, DOT.toPx(), Offset(last.right * size.width, last.top * size.height))
    }
}

private fun Modifier.selectable(
    viewModel: ReaderViewModel,
    page: Int,
    onDoubleTap: () -> Unit,
): Modifier =
    pointerInput(page) {
        detectTapGestures(onDoubleTap = { onDoubleTap() }, onTap = {
            viewModel.selection.clear()
            viewModel.annotations.openAt(page, it.x / size.width, it.y / size.height)
        })
    }.pointerInput(page) {
        val selection = viewModel.selection
        detectDragGesturesAfterLongPress(
            onDragStart = { selection.start(page, it.x / size.width, it.y / size.height) },
            onDrag = { change, _ ->
                change.consume()
                selection.extend(page, change.position.x / size.width, change.position.y / size.height)
            },
        )
    }

/** Only the squares of the zoomed page that are on screen are drawn. */
@Composable
private fun Tiles(
    pages: ReaderPages,
    index: Int,
    size: IntSize,
    visible: Rect,
    modifier: Modifier,
) {
    val drawn = remember(index, size.width) { mutableStateMapOf<Tile, Bitmap>() }
    val wanted =
        if (size.width == 0 || visible.isEmpty) {
            emptyList()
        } else {
            ((visible.top.toInt() / TILE)..((visible.bottom.toInt() - 1) / TILE)).flatMap { row ->
                ((visible.left.toInt() / TILE)..((visible.right.toInt() - 1) / TILE)).map { column ->
                    Tile(index, size.width, column, row)
                }
            }
        }
    LaunchedEffect(wanted) {
        delay(REST_MS)
        // Squares that left the screen are dropped here; the cache decides whether they stay in memory.
        drawn.keys.retainAll(wanted.toSet())
        wanted.filterNot(drawn::containsKey).forEach { tile -> pages.tile(tile)?.let { drawn[tile] = it } }
    }
    Canvas(modifier) {
        drawn.forEach { (tile, bitmap) ->
            drawImage(bitmap.asImageBitmap(), dstOffset = IntOffset(tile.column * TILE, tile.row * TILE))
        }
    }
}
