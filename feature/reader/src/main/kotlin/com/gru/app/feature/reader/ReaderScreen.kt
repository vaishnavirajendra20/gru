package com.gru.app.feature.reader

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
    val activity = LocalActivity.current
    // Going to the background stops the model; turning the device does not.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) viewModel.chat.stop()
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(modifier = Modifier.safeDrawingPadding()) {
            val wide = maxWidth >= SIDE_BY_SIDE
            val total = with(LocalDensity.current) { maxWidth.toPx() }
            val startShare = if (maxWidth >= EXPANDED) EXPANDED_SHARE else MEDIUM_SHARE
            var share by rememberSaveable { mutableFloatStateOf(startShare) }
            // On a narrow window the chat covers the reader, so Back returns to the page first.
            BackHandler(enabled = !wide && chatOpen) { chatOpen = false }
            Column(modifier = Modifier.fillMaxSize()) {
                Header(file.title, chatOpen, onBack, { chatOpen = !chatOpen }) {
                    Contents(file.sections) {
                        if (!wide) chatOpen = false
                        viewModel.goTo(it)
                    }
                }
                Row(modifier = Modifier.weight(1f)) {
                    if (wide || !chatOpen) {
                        val modifier = if (wide && chatOpen) Modifier.fillMaxWidth(share) else Modifier.fillMaxWidth()
                        PageList(viewModel, modifier.fillMaxHeight())
                    }
                    if (chatOpen) {
                        if (wide) Divider { dragged -> share = (share + dragged / total).coerceIn(LEAST_SHARE, MOST_SHARE) }
                        // A citation on a narrow window has to uncover the page it opens.
                        ChatPanel(viewModel, onOpenModels, Modifier.weight(1f).fillMaxHeight()) { if (!wide) chatOpen = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    title: String,
    chatOpen: Boolean,
    onBack: () -> Unit,
    onToggleChat: () -> Unit,
    actions: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
        TextButton(onClick = onToggleChat) {
            Text(stringResource(if (chatOpen) R.string.reader_hide_chat else R.string.reader_show_chat))
        }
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
