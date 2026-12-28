package com.gru.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.ingestion.Corner
import com.gru.app.core.ingestion.Quad
import com.gru.app.ui.common.GruButton

/** Cuts the page out of each photo and collects the pages into one document. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScanScreen(
    state: ScanState,
    viewModel: ScanViewModel,
    onPhoto: () -> Unit,
) {
    val name = stringResource(R.string.library_scan_name)
    var leaving by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.pages.isEmpty()) viewModel.cancel() else leaving = true }
    BackHandler(onBack = leave)
    if (leaving) Discard(onKeep = { leaving = false }, onThrow = viewModel::cancel)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.library_scan_pages, state.pages.size), style = MaterialTheme.typography.titleLarge)
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.failed) Text(stringResource(R.string.library_scan_failed), color = MaterialTheme.colorScheme.error)
            val photo = state.photo
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (photo != null) {
                    Box(modifier = Modifier.aspectRatio(photo.width.toFloat() / photo.height)) {
                        Image(photo.asImageBitmap(), stringResource(R.string.library_scan_photo), Modifier.fillMaxSize())
                        Corners(state.quad, viewModel::adjust)
                    }
                }
            }
            if (photo != null) {
                Text(stringResource(R.string.library_scan_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GruButton(onClick = viewModel::keepPage, enabled = !state.busy) { Text(stringResource(R.string.library_scan_use)) }
                    TextButton(onClick = { viewModel.adjust(Quad.FULL) }) { Text(stringResource(R.string.library_scan_whole)) }
                    TextButton(onClick = viewModel::discardPage) { Text(stringResource(R.string.library_scan_discard)) }
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GruButton(onClick = onPhoto, enabled = !state.busy) { Text(stringResource(R.string.library_scan_another)) }
                    GruButton(onClick = { viewModel.finish(name) }, enabled = !state.busy && state.pages.isNotEmpty()) {
                        Text(stringResource(R.string.library_scan_done))
                    }
                    TextButton(onClick = leave) { Text(stringResource(R.string.library_cancel)) }
                }
            }
        }
    }
}

@Composable
private fun Discard(
    onKeep: () -> Unit,
    onThrow: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.library_scan_discard_title)) },
        text = { Text(stringResource(R.string.library_scan_discard_note)) },
        confirmButton = { TextButton(onClick = onThrow) { Text(stringResource(R.string.library_scan_throw)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.library_scan_keep)) } },
    )
}

/** The outline of the page; dragging moves the nearest corner. */
@Composable
private fun Corners(
    quad: Quad,
    onChange: (Quad) -> Unit,
) {
    val current by rememberUpdatedState(quad)
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        modifier =
            Modifier.fillMaxSize().pointerInput(Unit) {
                var held = 0
                detectDragGestures(
                    onDragStart = { at ->
                        held =
                            current.corners.indices.minBy {
                                val corner = current.corners[it]
                                (Offset(corner.x * size.width, corner.y * size.height) - at).getDistanceSquared()
                            }
                    },
                ) { change, _ ->
                    change.consume()
                    val moved =
                        Corner(
                            (change.position.x / size.width).coerceIn(0f, 1f),
                            (change.position.y / size.height).coerceIn(0f, 1f),
                        )
                    onChange(current.moved(held, moved))
                }
            },
    ) {
        val points = quad.corners.map { Offset(it.x * size.width, it.y * size.height) }
        val outline =
            Path().apply {
                moveTo(points[0].x, points[0].y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
        drawPath(outline, color, style = Stroke(3.dp.toPx()))
        points.forEach { drawCircle(color, 14.dp.toPx(), it) }
    }
}
