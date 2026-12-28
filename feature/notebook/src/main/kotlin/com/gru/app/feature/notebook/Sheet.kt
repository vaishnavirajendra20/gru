package com.gru.app.feature.notebook

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gru.app.core.model.NotePage
import com.gru.app.ui.common.Space
import com.gru.app.ui.common.coverOf

private val BINDING = 10.dp
private const val TURN_MS = 220
private const val TURN_FROM = 0.25f

/** The open page: a sheet bound on the left in the colour of its notebook's cover. */
@Composable
internal fun Sheet(
    page: NotePage,
    open: OpenPage,
    viewModel: NotePageViewModel,
    modifier: Modifier = Modifier,
) {
    // A short slide in from the side the page was turned from. The system's animation setting is followed.
    val slide = remember { Animatable(0f) }
    val last = remember { mutableIntStateOf(open.number) }
    LaunchedEffect(page.id) {
        val from = open.number.compareTo(last.intValue)
        last.intValue = open.number
        slide.snapTo(from * TURN_FROM)
        slide.animateTo(0f, tween(TURN_MS))
    }
    Surface(
        modifier.fillMaxWidth().graphicsLayer { translationX = slide.value * size.width },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        BoxWithConstraints {
            val tall = maxHeight
            Box(Modifier.width(BINDING).fillMaxHeight().background(coverOf(page.notebookId)))
            // Each page keeps its own place when it is scrolled.
            key(page.id) {
                Column(
                    Modifier
                        .padding(start = BINDING)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = tall)
                        .paper(page.template)
                        .takesWords(viewModel::drop)
                        .padding(start = RED_LINE + Space.small, end = Space.medium),
                ) {
                    Box(Modifier.onTheLines()) { Title(page, viewModel) }
                    open.blocks.forEach { block ->
                        key(block.id) { Box(Modifier.onTheLines()) { Block(block, viewModel) } }
                    }
                    Box(Modifier.onTheLines()) { Adding(page.id, viewModel) }
                }
            }
        }
    }
}

@Composable
private fun Title(
    page: NotePage,
    viewModel: NotePageViewModel,
) {
    PaperText(
        viewModel.words.titles[page.id] ?: page.title,
        { viewModel.words.title(page.id, it) },
        stringResource(R.string.note_title),
        MaterialTheme.typography.headlineSmall,
        singleLine = true,
    )
}
