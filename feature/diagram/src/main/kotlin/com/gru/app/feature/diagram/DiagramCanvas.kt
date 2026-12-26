package com.gru.app.feature.diagram

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.withTranslation
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.Point
import kotlin.math.abs
import com.gru.app.core.diagram.Box as NodeBox

private const val SMALLEST = 0.2f
private const val LARGEST = 3f

/** Text must stay readable, so a large diagram opens at this size and is moved about instead of shrunk to fit. */
private const val READABLE = 0.6f

/** What is on screen: the diagram point at the middle, and how large a unit is compared with a dp. */
private data class View(
    val zoom: Float,
    val middle: Offset,
)

private fun fitted(
    boxes: List<NodeBox>,
    size: IntSize,
    density: Float,
    least: Float,
): View {
    val (left, top, width, height) = bounds(boxes)
    val fit = minOf(size.width / density / width, size.height / density / height)
    return View(fit.coerceIn(least, 1f), Offset(left + width / 2, top + height / 2))
}

/** The diagram, moved with a finger or stylus and zoomed with two fingers. */
@Composable
internal fun DiagramCanvas(
    diagram: Diagram,
    boxes: List<NodeBox>,
    painter: Painter,
    picked: String?,
    onPick: (String?) -> Unit,
    onDrag: (String, Point, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    var moved by remember(diagram.id) { mutableStateOf<View?>(null) }
    val view = moved ?: fitted(boxes, size, density, READABLE)
    val latest by rememberUpdatedState(view)
    val shown by rememberUpdatedState(boxes)
    val described = stringResource(R.string.diagram_canvas, boxes.size)

    fun toDiagram(at: Offset): Offset {
        val scale = latest.zoom * density
        return latest.middle + (at - Offset(size.width / 2f, size.height / 2f)) / scale
    }
    Box(modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { size = it }
                .semantics { contentDescription = described }
                .pointerInput(Unit) {
                    gestures(
                        boxAt = { at ->
                            val point = toDiagram(at)
                            shown.lastOrNull {
                                abs(point.x - it.center.x) <= it.width / 2 && abs(point.y - it.center.y) <= it.height / 2
                            }
                        },
                        unit = { latest.zoom * density },
                        onPick = onPick,
                        onDrag = { id, to, done ->
                            // Held still while a box moves, so that the diagram does not refit under the finger.
                            if (moved == null) moved = latest
                            onDrag(id, to, done)
                        },
                        onView = { pan, zoom ->
                            val next = (latest.zoom * zoom).coerceIn(SMALLEST, LARGEST)
                            moved = View(next, latest.middle - pan / (next * density))
                        },
                    )
                },
        ) {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.withTranslation(size.width / 2f, size.height / 2f) {
                    scale(view.zoom * density, view.zoom * density)
                    translate(-view.middle.x, -view.middle.y)
                    painter.draw(this, diagram, boxes, picked)
                }
            }
        }
        TextButton(onClick = { moved = fitted(boxes, size, density, SMALLEST) }, Modifier.align(Alignment.BottomEnd)) {
            Text(stringResource(R.string.diagram_fit))
        }
    }
}
