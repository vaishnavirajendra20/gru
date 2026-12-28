package com.gru.app.feature.diagram

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.diagram.layout
import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramType
import com.gru.app.ui.common.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PICTURE = 150.dp
private val NARROWEST = 260.dp

/** The saved diagrams as cards with a small drawing of each, narrowed by what is typed in the search box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Saved(
    all: List<Diagram>,
    onOpen: (String) -> Unit,
    onDelete: (Diagram) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        search,
        { search = it },
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.diagrams_search)) },
        singleLine = true,
    )
    val shown = all.filter { it.title.contains(search.trim(), ignoreCase = true) }
    if (shown.isEmpty()) Text(stringResource(R.string.diagrams_no_match))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.medium),
        verticalArrangement = Arrangement.spacedBy(Space.medium),
    ) {
        shown.forEach { diagram -> Tile(diagram, Modifier.weight(1f).widthIn(min = NARROWEST), onOpen, onDelete) }
    }
}

@Composable
private fun Tile(
    diagram: Diagram,
    modifier: Modifier,
    onOpen: (String) -> Unit,
    onDelete: (Diagram) -> Unit,
) {
    Card(
        onClick = { onOpen(diagram.id) },
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(Space.medium), verticalArrangement = Arrangement.spacedBy(Space.small)) {
            Thumbnail(diagram)
            Text(diagram.title, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(diagram.type.nameRes()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
            TextButton(onClick = { onDelete(diagram) }) { Text(stringResource(R.string.diagrams_delete)) }
        }
    }
}

/** The diagram itself, drawn small away from the main thread; a plain space while it is, or if it cannot be. */
@Composable
private fun Thumbnail(diagram: Diagram) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val palette = palette(colors)
    val square = diagram.type == DiagramType.FLOWCHART || diagram.type == DiagramType.TIMELINE
    val drawn by produceState<Bitmap?>(null, diagram, palette, square) {
        value =
            withContext(Dispatchers.Default) {
                runCatching {
                    val painter = Painter(palette, square) { edge -> linkWords(edge, context::getString) }
                    thumbnail(painter, colors.surfaceContainerLowest.toArgb(), diagram, layout(diagram))
                }.getOrNull()
            }
    }
    Box(Modifier.fillMaxWidth().height(PICTURE).background(colors.surfaceContainerLowest, MaterialTheme.shapes.small)) {
        // The title below says what it is.
        drawn?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}
