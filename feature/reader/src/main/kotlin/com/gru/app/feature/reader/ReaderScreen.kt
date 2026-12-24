package com.gru.app.feature.reader

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.DocumentSection

// Widths and shares from the UX spec, sections 2 and 5.3.
private val SIDE_BY_SIDE = 600.dp
private val EXPANDED = 840.dp
private const val EXPANDED_SHARE = 0.6f
private const val MEDIUM_SHARE = 0.55f
private const val LEAST_SHARE = 0.35f
private const val MOST_SHARE = 0.7f
private val HANDLE = 16.dp
private val INDENT = 12.dp

/** What is open over the reader. */
private enum class Panel { NONE, PAGES, MARKS }

/** Plan Part 2.15: the pages of one file beside a chat about it. */
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpen: (String) -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    LaunchedEffect(viewModel) { viewModel.open.collect(onOpen) }
    val file by viewModel.file.collectAsStateWithLifecycle()
    var chatOpen by rememberSaveable { mutableStateOf(true) }
    var paged by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    ScreenEffects(viewModel)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(modifier = Modifier.safeDrawingPadding()) {
            val wide = maxWidth >= SIDE_BY_SIDE
            val total = with(LocalDensity.current) { maxWidth.toPx() }
            val startShare = if (maxWidth >= EXPANDED) EXPANDED_SHARE else MEDIUM_SHARE
            var share by rememberSaveable { mutableFloatStateOf(startShare) }
            // On a narrow window the chat covers the reader, so Back returns to the page first.
            BackHandler(enabled = !wide && chatOpen) { chatOpen = false }
            // Arriving from a library search, the hit is what was asked for, so the chat must not cover it.
            val searching =
                viewModel.find.state
                    .collectAsStateWithLifecycle()
                    .value.open
            LaunchedEffect(searching) { if (searching && !wide) chatOpen = false }
            Column(modifier = Modifier.fillMaxSize()) {
                // A narrow window has no room for the chat, the pages and the tools together.
                val uncover = { if (!wide) chatOpen = false }
                Header(file.title, wide, onBack) {
                    Actions(viewModel, file.sections, chatOpen, uncover, { panel = it }) { chatOpen = !chatOpen }
                }
                FindBar(viewModel)
                Box(modifier = Modifier.weight(1f)) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (wide || !chatOpen) {
                            val modifier = if (wide && chatOpen) Modifier.fillMaxWidth(share) else Modifier.fillMaxWidth()
                            PageList(viewModel, paged, modifier.fillMaxHeight())
                        }
                        if (chatOpen) {
                            if (wide) Divider { dragged -> share = (share + dragged / total).coerceIn(LEAST_SHARE, MOST_SHARE) }
                            // A citation on a narrow window has to uncover the page it opens.
                            ChatPanel(viewModel, onOpenModels, Modifier.weight(1f).fillMaxHeight(), uncover)
                        }
                    }
                    // Over the page, not above it: moving the page would move the words from under the finger.
                    SelectionBar(viewModel, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        Panels(viewModel, panel, paged, { paged = it }) { panel = Panel.NONE }
        AnnotationDialog(viewModel) { chatOpen = true }
    }
}

@Composable
private fun Panels(
    viewModel: ReaderViewModel,
    panel: Panel,
    paged: Boolean,
    onPaged: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    when (panel) {
        Panel.PAGES -> {
            PagesPanel(viewModel, paged, onPaged, onClose)
        }

        Panel.MARKS -> {
            AnnotationList(viewModel, onClose)
        }

        Panel.NONE -> {}
    }
}

@Composable
private fun Header(
    title: String,
    wide: Boolean,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (wide) actions()
        }
        if (!wide) Row(Modifier.horizontalScroll(rememberScrollState())) { actions() }
    }
}

@Composable
private fun Actions(
    viewModel: ReaderViewModel,
    sections: List<DocumentSection>,
    chatOpen: Boolean,
    uncover: () -> Unit,
    onPanel: (Panel) -> Unit,
    onToggleChat: () -> Unit,
) {
    TextButton(onClick = {
        uncover()
        viewModel.find.open()
    }) { Text(stringResource(R.string.reader_find)) }
    TextButton(onClick = {
        uncover()
        onPanel(Panel.PAGES)
    }) { Text(stringResource(R.string.reader_pages)) }
    TextButton(onClick = {
        uncover()
        onPanel(Panel.MARKS)
    }) { Text(stringResource(R.string.mark_list_open)) }
    Contents(sections) {
        uncover()
        viewModel.goTo(it)
    }
    TextButton(onClick = onToggleChat) {
        Text(stringResource(if (chatOpen) R.string.reader_hide_chat else R.string.reader_show_chat))
    }
}

/** What happens as the screen is left or covered. */
@Composable
private fun ScreenEffects(viewModel: ReaderViewModel) {
    // Time on screen is counted from each return to it.
    LifecycleResumeEffect(viewModel) {
        val since = SystemClock.elapsedRealtime()
        onPauseOrDispose { viewModel.place.leave(SystemClock.elapsedRealtime() - since) }
    }
    val activity = LocalActivity.current
    // Going to the background stops the model; turning the device does not.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.chat.stop()
    }
}

/** The headings of the file, indented by depth; choosing one shows its first page. */
@Composable
private fun Contents(
    sections: List<DocumentSection>,
    onChoose: (Int) -> Unit,
) {
    if (sections.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.reader_contents)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            sections.forEach { section ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.reader_contents_entry, section.title, section.startPage),
                            Modifier.padding(start = INDENT * (section.level - 1)),
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(section.startPage)
                    },
                )
            }
        }
    }
}

@Composable
private fun Divider(onDrag: (Float) -> Unit) {
    val description = stringResource(R.string.reader_divider)
    Box(
        modifier =
            Modifier
                .width(HANDLE)
                .fillMaxHeight()
                .semantics { contentDescription = description }
                .draggable(rememberDraggableState(onDrag), Orientation.Horizontal),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
    }
}
