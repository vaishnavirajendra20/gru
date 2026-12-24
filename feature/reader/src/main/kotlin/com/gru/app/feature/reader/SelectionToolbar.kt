package com.gru.app.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.annotation.StringRes
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.NoteDrag
import com.gru.app.core.model.SourceLink
import com.gru.app.core.model.StudyAction

// Under this width only the first actions are on the bar and the rest are behind "More" (finding W-04).
private val ALL_ACTIONS = 600.dp
private const val FIRST_ACTIONS = 3

// Between the bar and the words it belongs to.
private val GAP = 8.dp

/** Something chosen on the toolbar. */
internal sealed interface Choice {
    data class Study(
        val action: StudyAction,
    ) : Choice

    data class Paint(
        val type: AnnotationType,
        val colour: HighlightColour,
    ) : Choice

    data object Note : Choice

    data object Save : Choice

    data object Copy : Choice

    data object Clear : Choice
}

// The other actions are reached elsewhere: a summary by asking for one, the rest when their stages build them.
private val TOOLBAR =
    listOf(
        StudyAction.EXPLAIN,
        StudyAction.EXPAND,
        StudyAction.SHORTEN,
        StudyAction.ASK,
        StudyAction.TEST,
        StudyAction.VISUALIZE,
    )

internal val StudyAction.label: Int
    @StringRes get() =
        when (this) {
            StudyAction.EXPLAIN -> R.string.action_explain
            StudyAction.EXPAND -> R.string.action_expand
            StudyAction.SHORTEN -> R.string.action_shorten
            StudyAction.ASK -> R.string.action_ask
            StudyAction.TEST -> R.string.action_test
            StudyAction.VISUALIZE -> R.string.action_visualize
            StudyAction.PRACTICE_QUESTION -> R.string.action_practice
            StudyAction.CHECK_WORK -> R.string.action_check
            StudyAction.SUMMARIZE -> R.string.action_summarize
        }

/**
 * Where the bar goes, in the reading area: above [words], below them when there is no room above, and always inside
 * the area. It lies over the page, so the words do not move (finding W-03).
 */
internal fun barPosition(
    words: Rect,
    bar: IntSize,
    area: IntSize,
    gap: Int,
): IntOffset {
    val above = words.top - gap - bar.height
    val y = if (above >= 0) above else words.bottom + gap
    val x = words.center.x - bar.width / 2
    return IntOffset(
        x.toInt().coerceIn(0, maxOf(0, area.width - bar.width)),
        y.toInt().coerceIn(0, maxOf(0, area.height - bar.height)),
    )
}

/** The chosen words as something to drop on a notebook page, which keeps where they are from. */
private fun dragged(
    words: String,
    documentId: String,
    page: Int,
): DragAndDropTransferData {
    val clip = ClipData.newPlainText(null, words)
    clip.description.extras =
        PersistableBundle().apply {
            putString(NoteDrag.DOCUMENT, documentId)
            putInt(NoteDrag.PAGE, page)
        }
    return DragAndDropTransferData(clip)
}

/** The toolbar by the selected words; [words] is where they are in the reading area. */
@Composable
internal fun BoxWithConstraintsScope.SelectionOverlay(
    viewModel: ReaderViewModel,
    words: () -> Rect?,
    onStudy: (StudyAction) -> Unit,
) {
    val selection by viewModel.selection.state.collectAsStateWithLifecycle()
    val noText by viewModel.selection.noText.collectAsStateWithLifecycle()
    if (noText) {
        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), tonalElevation = 3.dp) {
            Text(stringResource(R.string.reader_no_text), Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
    val chosen = selection ?: return
    val context = LocalContext.current
    val place =
        Modifier.layout { measurable, constraints ->
            val bar = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            val area = IntSize(constraints.maxWidth, constraints.maxHeight)
            layout(area.width, area.height) {
                words()?.let { bar.place(barPosition(it, IntSize(bar.width, bar.height), area, GAP.roundToPx())) }
            }
        }
    Box(place) {
        val drag = { dragged(chosen.text, chosen.source.documentId, chosen.page) }.takeIf { LocalNotesShown.current }
        SelectionToolbar(this@SelectionOverlay.maxWidth < ALL_ACTIONS, drag) { choice ->
            when (choice) {
                is Choice.Study -> {
                    onStudy(choice.action)
                }

                is Choice.Paint -> {
                    viewModel.annotations.mark(chosen, choice.type, choice.colour)
                    viewModel.selection.clear()
                }

                Choice.Note -> {
                    viewModel.annotations.note(chosen)
                    viewModel.selection.clear()
                }

                Choice.Save -> {
                    viewModel.notes.offer(Saving(BlockKind.EXCERPT, chosen.text, SourceLink(chosen.source.documentId, chosen.page)))
                    viewModel.selection.clear()
                }

                Choice.Copy -> {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, chosen.text))
                }

                Choice.Clear -> {
                    viewModel.selection.clear()
                }
            }
        }
    }
}

/** The study actions in the order of the UX spec, with marking and copying behind "More" (plan T4.5.1). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionToolbar(
    compact: Boolean,
    drag: (() -> DragAndDropTransferData)? = null,
    onChoose: (Choice) -> Unit,
) {
    val shown = if (compact) TOOLBAR.take(FIRST_ACTIONS) else TOOLBAR
    Surface(shape = MaterialTheme.shapes.medium, tonalElevation = 3.dp, shadowElevation = 6.dp) {
        // Wraps rather than cuts off when the text is very large.
        FlowRow(Modifier.padding(horizontal = 4.dp)) {
            shown.forEach { action ->
                TextButton(onClick = { onChoose(Choice.Study(action)) }) { Text(stringResource(action.label)) }
            }
            More(TOOLBAR - shown.toSet(), onChoose)
            drag?.let { words ->
                Text(
                    stringResource(R.string.reader_drag),
                    Modifier.dragAndDropSource { _ -> words() }.padding(horizontal = 12.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun More(
    actions: List<StudyAction>,
    onChoose: (Choice) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val choose = { choice: Choice ->
        open = false
        onChoose(choice)
    }
    Box {
        TextButton(onClick = { open = true }) { Text(stringResource(R.string.action_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem({ Text(stringResource(action.label)) }, { choose(Choice.Study(action)) })
            }
            HighlightColour.entries.forEach { colour ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.mark_highlight_in, stringResource(colour.label))) },
                    onClick = { choose(Choice.Paint(AnnotationType.HIGHLIGHT, colour)) },
                    leadingIcon = { Swatch(colour) },
                )
            }
            DropdownMenuItem(
                { Text(stringResource(R.string.mark_underline)) },
                { choose(Choice.Paint(AnnotationType.UNDERLINE, HighlightColour.BLUE)) },
            )
            DropdownMenuItem({ Text(stringResource(R.string.mark_add_note)) }, { choose(Choice.Note) })
            DropdownMenuItem({ Text(stringResource(R.string.save_to_notebook)) }, { choose(Choice.Save) })
            DropdownMenuItem({ Text(stringResource(R.string.reader_copy)) }, { choose(Choice.Copy) })
            DropdownMenuItem({ Text(stringResource(R.string.reader_clear)) }, { choose(Choice.Clear) })
        }
    }
}
