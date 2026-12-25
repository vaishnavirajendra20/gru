package com.gru.app.feature.notebook

import android.graphics.Bitmap
import android.view.InputDevice
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.InkEdit
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.InkSvg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream

private const val PICTURE_WIDTH = 2000
private const val DASH = 12f
private val Highlight = Color(0x33E53935)

/** A drawing, full screen, with its pens (UX spec 6.2). Every finished line is saved; there is no save button. */
@Composable
internal fun InkScreen(
    drawing: Drawing,
    saveFailed: Boolean,
    onDone: () -> Unit,
) {
    val session = drawing.session
    BackHandler(onBack = onDone)
    Column(Modifier.fillMaxSize().undoKeys(session)) {
        var reading by rememberSaveable { mutableStateOf(false) }
        Tools(drawing, onDone) { reading = !reading }
        if (saveFailed) Text(stringResource(R.string.ink_not_saved), color = MaterialTheme.colorScheme.error)
        Sheet(session, drawing)
        if (reading) ReadingPanel(drawing)
    }
}

/** Ctrl+Z takes back and Ctrl+Y or Ctrl+Shift+Z brings again, as the buttons do (plan T4.9.1). */
@Composable
private fun Modifier.undoKeys(session: InkSession): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(session) { focus.requestFocus() }
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Z -> if (event.isShiftPressed) session.redo() else session.undo()
            Key.Y -> session.redo()
            else -> return@onPreviewKeyEvent false
        }
        true
    }.focusRequester(focus)
        .focusable()
}

/** Two strips that scroll sideways, so that the sheet keeps most of a small screen. */
@Composable
private fun Tools(
    drawing: Drawing,
    onDone: () -> Unit,
    onRead: () -> Unit,
) {
    val session = drawing.session
    Strip {
        TextButton(onClick = onDone) { Text(stringResource(R.string.ink_done)) }
        TextButton(onClick = session::undo, enabled = session.canUndo) { Text(stringResource(R.string.ink_undo)) }
        TextButton(onClick = session::redo, enabled = session.canRedo) { Text(stringResource(R.string.ink_redo)) }
        Chip(R.string.ink_finger, drawing.touch.fingerDraws) { drawing.touch.fingerDraws = !drawing.touch.fingerDraws }
        TextButton(onClick = session::addSpace) { Text(stringResource(R.string.ink_more_space)) }
        TextButton(onClick = onRead) { Text(stringResource(R.string.ink_read)) }
        Exports(session)
    }
    Strip {
        if (session.selected.isNotEmpty()) {
            TextButton(onClick = session::deleteSelected) { Text(stringResource(R.string.ink_delete)) }
        }
        InkMode.entries.forEach { mode ->
            Chip(mode.label, session.mode == mode) { session.choose(mode) }
        }
        if (session.mode == InkMode.PEN || session.mode == InkMode.HIGHLIGHTER) {
            InkColours.forEach { (name, colour) -> Chip(name, session.colour == colour) { session.colour = colour } }
            InkWidths.zip(listOf(R.string.ink_fine, R.string.ink_medium, R.string.ink_thick)).forEach { (width, name) ->
                Chip(name, session.width == width) { session.width = width }
            }
        }
    }
}

@Composable
private fun Strip(tools: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = tools,
    )
}

private val InkMode.label
    get() =
        when (this) {
            InkMode.PEN -> R.string.ink_pen
            InkMode.HIGHLIGHTER -> R.string.ink_highlighter
            InkMode.ERASER -> R.string.ink_eraser
            InkMode.RUBBER -> R.string.ink_rubber
            InkMode.LASSO -> R.string.ink_lasso
        }

@Composable
private fun Chip(
    name: Int,
    chosen: Boolean,
    choose: () -> Unit,
) {
    FilterChip(chosen, choose, { Text(stringResource(name)) })
}

/** The drawing on its own as a picture or as lines that can be scaled (plan T4.7.5). */
@Composable
private fun Exports(session: InkSession) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun write(
        to: android.net.Uri?,
        what: (OutputStream) -> Unit,
    ) {
        if (to == null) return
        scope.launch {
            val done =
                withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(to, "wt")?.use(what) != null
                    } catch (ignored: IOException) {
                        false
                    } catch (ignored: SecurityException) {
                        false
                    }
                }
            val said = if (done) R.string.notes_exported else R.string.notes_export_failed
            Toast.makeText(context, said, Toast.LENGTH_SHORT).show()
        }
    }
    val png =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
            val sheet = session.shown
            write(uri) { inkPicture(sheet, PICTURE_WIDTH).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    val svg =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
            val sheet = session.shown
            write(uri) { it.write(InkSvg.write(sheet).toByteArray()) }
        }
    TextButton(onClick = { png.launch("drawing.png") }) { Text(stringResource(R.string.ink_export_png)) }
    TextButton(onClick = { svg.launch("drawing.svg") }) { Text(stringResource(R.string.ink_export_svg)) }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ColumnScope.Sheet(
    session: InkSession,
    drawing: Drawing,
) {
    val view = LocalView.current
    val viewport = drawing.viewport

    LaunchedEffect(session.shown.height) { viewport.move(Offset.Zero, 1f, Offset.Zero, session.shown) }
    val description = stringResource(R.string.ink_sheet)
    Box(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag(description)
            .onSizeChanged {
                viewport.fit(it.width.toFloat(), it.height.toFloat(), session.shown)
            }.pointerInteropFilter { event ->
                // Points as the pen gives them, not held back until the next frame.
                view.requestUnbufferedDispatch(event)
                !drawing.asFirstDrawn && drawing.touch.on(event)
            },
    ) {
        // Finished lines have a layer of their own, so that the line being drawn does not redraw them all.
        Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
            onSheet(viewport) {
                drawRect(
                    Color.White,
                    size =
                        androidx.compose.ui.geometry
                            .Size(InkSheet.WIDTH, session.shown.height),
                )
                val sheet = if (drawing.asFirstDrawn) InkEdit.original(session.shown) else session.shown
                drawIntoCanvas { it.nativeCanvas.drawInk(sheet.strokes) }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            // Read so that this draws again as points arrive.
            if (session.drawn < 0) return@Canvas
            onSheet(viewport) {
                session.line?.let { line -> drawIntoCanvas { it.nativeCanvas.drawInk(listOf(line)) } }
                marks(session)
                drawing.highlight?.let { box ->
                    drawRect(
                        Highlight,
                        Offset(box.left, box.top),
                        androidx.compose.ui.geometry
                            .Size(box.right - box.left, box.bottom - box.top),
                    )
                }
            }
        }
    }
}

private fun DrawScope.onSheet(
    viewport: InkViewport,
    draw: DrawScope.() -> Unit,
) {
    withTransform({
        translate(viewport.offset.x, viewport.offset.y)
        scale(viewport.scale, viewport.scale, Offset.Zero)
    }, draw)
}

/** The lasso being drawn and the box round what it chose. */
private fun DrawScope.marks(session: InkSession) {
    val dashed = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)))
    session.loop.zipWithNext { a, b ->
        drawLine(Color.Gray, Offset(a.x, a.y), Offset(b.x, b.y), dashed.width, pathEffect = dashed.pathEffect)
    }
    val box = InkEdit.bounds(session.shown.strokes.filterIndexed { i, _ -> i in session.selected }) ?: return
    drawRect(
        Color.Gray,
        Offset(box.left, box.top),
        androidx.compose.ui.geometry
            .Size(box.right - box.left, box.bottom - box.top),
        style = dashed,
    )
}

/** True when a pen has ever been part of this device; without one a finger must be able to write. */
internal fun hasStylus(): Boolean =
    InputDevice.getDeviceIds().any { InputDevice.getDevice(it)?.supportsSource(InputDevice.SOURCE_STYLUS) == true }
