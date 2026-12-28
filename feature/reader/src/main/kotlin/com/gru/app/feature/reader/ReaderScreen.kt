package com.gru.app.feature.reader

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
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
import com.gru.app.core.model.StudyAction
import com.gru.app.ui.common.CountsAsStudy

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
    notes: (@Composable (Modifier) -> Unit)? = null,
    hinge: Int? = null,
    calm: Boolean = false,
) {
    LaunchedEffect(viewModel) { viewModel.open.collect(onOpen) }
    var paged by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    val open = rememberSaveable { mutableStateOf(true) }
    val sheet = rememberSaveable { mutableStateOf(SheetHeight.PEEK) }
    val side = rememberSaveable { mutableStateOf(Side.TUTOR) }
    ScreenEffects(viewModel)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(modifier = Modifier.safeDrawingPadding()) {
            val chat = ChatPlace(maxWidth >= SIDE_BY_SIDE, open, sheet, side)
            KeepOpen(chat)
            // On a narrow window the chat is a sheet over the page, so Back lowers it first.
            BackHandler(enabled = !chat.wide && chat.shown) { chat.uncover() }
            // Arriving from a library search, the hit is what was asked for, so the chat must not cover it.
            val searching =
                viewModel.find.state
                    .collectAsStateWithLifecycle()
                    .value.open
            LaunchedEffect(searching) { if (searching) chat.uncover() }
            Column(modifier = Modifier.fillMaxSize().shortcuts(viewModel, chat)) {
                val file by viewModel.file.collectAsStateWithLifecycle()
                Header(file.title, chat.wide, onBack) { Tools(calm) { Actions(viewModel, file.sections, chat) { panel = it } } }
                FindBar(viewModel)
                val startShare = if (this@BoxWithConstraints.maxWidth >= EXPANDED) EXPANDED_SHARE else MEDIUM_SHARE
                val split = Split(startShare, hinge, notes)
                Reading(viewModel, chat, paged, split, onOpenModels, Modifier.weight(1f))
            }
            AnnotationDialog(viewModel, chat::show)
            SaveDialog(viewModel.notes)
        }
        Panels(viewModel, panel, paged, { paged = it }) { panel = Panel.NONE }
    }
}

/** A panel in use stays open when the window becomes wider or narrower (plan T4.8.2). */
@Composable
private fun KeepOpen(place: ChatPlace) {
    var wasWide by rememberSaveable { mutableStateOf(place.wide) }
    LaunchedEffect(place.wide) {
        if (wasWide != place.wide) place.follow()
        wasWide = place.wide
    }
}

/** How the area is divided: where the divider starts, where a fold is, and what else the panel can hold. */
private class Split(
    val start: Float,
    val hinge: Int?,
    val notes: (@Composable (Modifier) -> Unit)?,
)

/** The pages and the panel: side by side on a wide window, the panel a sheet under the page on a narrow one. */
@Composable
private fun Reading(
    viewModel: ReaderViewModel,
    place: ChatPlace,
    paged: Boolean,
    split: Split,
    onOpenModels: () -> Unit,
    modifier: Modifier,
) {
    val notesShown = place.shown && place.side == Side.NOTES
    val pages = @Composable { area: Modifier ->
        CompositionLocalProvider(LocalNotesShown provides notesShown) {
            PageList(viewModel, paged, area) { study(viewModel, place, it) }
        }
    }
    val now by rememberUpdatedState(place)
    val notes by rememberUpdatedState(split.notes)
    // Movable, so that what is in the panel survives its move between beside the page and under it.
    val panel =
        remember {
            movableContentOf { area: Modifier ->
                SidePanel(now.side, { now.side = it }, notes, area) { inside ->
                    // A citation on a narrow window has to uncover the page it opens.
                    ChatPanel(viewModel, onOpenModels, inside) { if (!now.wide) now.beside() }
                }
            }
        }
    if (place.wide) {
        SideBySide(place.shown, split, modifier, pages, panel)
    } else {
        Column(modifier) {
            if (place.sheet != SheetHeight.FULL) pages(Modifier.weight(1f).fillMaxWidth())
            val height = if (place.sheet == SheetHeight.PEEK) Modifier else Modifier.weight(1f)
            ChatSheet(place.sheet, place::resize, height, panel)
        }
    }
}

@Composable
private fun SideBySide(
    shown: Boolean,
    split: Split,
    modifier: Modifier,
    pages: @Composable (Modifier) -> Unit,
    panel: @Composable (Modifier) -> Unit,
) {
    var share by rememberSaveable { mutableFloatStateOf(split.start) }
    var left by remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(modifier.onGloballyPositioned { left = it.positionInWindow().x }) {
        val total = with(LocalDensity.current) { maxWidth.toPx() }
        // On a folding screen the divider starts at the fold; it can still be dragged.
        LaunchedEffect(split.hinge, left != null, total) {
            val at = left ?: return@LaunchedEffect
            split.hinge?.let { hingeShare(it, at, total, LEAST_SHARE..MOST_SHARE) }?.let { share = it }
        }
        Row(Modifier.fillMaxSize()) {
            pages((if (shown) Modifier.fillMaxWidth(share) else Modifier.fillMaxWidth()).fillMaxHeight())
            if (shown) {
                Divider { dragged -> share = (share + dragged / total).coerceIn(LEAST_SHARE, MOST_SHARE) }
                panel(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** Sends the chosen action for the selected words; false when there are none. */
private fun study(
    viewModel: ReaderViewModel,
    place: ChatPlace,
    action: StudyAction,
): Boolean {
    val chosen = viewModel.selection.state.value ?: return false
    viewModel.actions.dispatch(actionRequest(action, chosen, viewModel.file.value.sections))
    place.beside()
    // The words stay in sight while the reply is read (finding W-05).
    viewModel.showBoxes(chosen.page, chosen.boxes, drawn = true)
    viewModel.selection.clear()
    return true
}

/** Takes key presses for the whole reader, whichever part of it has the cursor (UX spec 6.3). */
@Composable
private fun Modifier.shortcuts(
    viewModel: ReaderViewModel,
    chat: ChatPlace,
): Modifier {
    val focus = remember { FocusRequester() }
    val selected =
        viewModel.selection.state
            .collectAsStateWithLifecycle()
            .value != null
    // Keys go to what has the cursor, so the reader takes it when it opens and when words are picked.
    LaunchedEffect(selected) { focus.requestFocus() }
    return onPreviewKeyEvent { event ->
        val pressed = shortcut(event.key, event.isCtrlPressed, event.isShiftPressed)
        event.type == KeyEventType.KeyDown && pressed != null && press(pressed, viewModel, chat)
    }.focusRequester(focus)
        .focusable()
}

private fun press(
    pressed: Shortcut,
    viewModel: ReaderViewModel,
    chat: ChatPlace,
): Boolean {
    when (pressed) {
        is Shortcut.Study -> {
            // Ask works without a selection too: it puts the cursor in the question.
            if (!study(viewModel, chat, pressed.action)) {
                if (pressed.action != StudyAction.ASK) return false
                chat.show()
                viewModel.chat.wantQuestion()
            }
        }

        Shortcut.Find -> {
            chat.uncover()
            viewModel.find.open()
        }

        Shortcut.ToggleChat -> {
            chat.toggle()
        }

        Shortcut.Close -> {
            if (viewModel.selection.state.value == null) return false
            viewModel.selection.clear()
        }
    }
    return true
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

/** The tools above the page, folded behind one button when less is wanted on screen. */
@Composable
private fun Tools(
    folded: Boolean,
    tools: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (!folded || open) tools()
    if (folded) {
        TextButton(onClick = { open = !open }) {
            Text(stringResource(if (open) R.string.reader_fewer_tools else R.string.reader_more_tools))
        }
    }
}

@Composable
private fun Actions(
    viewModel: ReaderViewModel,
    sections: List<DocumentSection>,
    chat: ChatPlace,
    onPanel: (Panel) -> Unit,
) {
    TextButton(onClick = {
        chat.uncover()
        viewModel.find.open()
    }) { Text(stringResource(R.string.reader_find)) }
    TextButton(onClick = {
        chat.uncover()
        onPanel(Panel.PAGES)
    }) { Text(stringResource(R.string.reader_pages)) }
    TextButton(onClick = {
        chat.uncover()
        onPanel(Panel.MARKS)
    }) { Text(stringResource(R.string.mark_list_open)) }
    Contents(sections) {
        chat.uncover()
        viewModel.goTo(it)
    }
    TextButton(onClick = chat::toggle) {
        Text(stringResource(if (chat.shown) R.string.reader_hide_chat else R.string.reader_show_chat))
    }
}

/** What happens as the screen is left or covered. */
@Composable
private fun ScreenEffects(viewModel: ReaderViewModel) {
    CountsAsStudy()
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
