package com.gru.app.feature.reader

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// A drag of this many pixels moves the sheet one height.
private const val DRAG_STEP = 60f

/** What the panel beside the pages can hold (plan T4.8.1). */
internal enum class Side(
    val label: Int,
) {
    TUTOR(R.string.side_tutor),
    NOTES(R.string.side_notes),
    DIAGRAM(R.string.side_diagram),
}

/** How much of a narrow window the chat takes from the bottom; [PEEK] is only its title line. */
internal enum class SheetHeight {
    PEEK,
    HALF,
    FULL,
    ;

    fun step(up: Int) = entries[(ordinal + up).coerceIn(0, entries.lastIndex)]
}

/**
 * Where the chat is: beside the page on a wide window, where it is [open] or not, and a sheet under the page on a
 * narrow one, where it has a [height].
 */
internal class ChatPlace(
    val wide: Boolean,
    private val open: MutableState<Boolean>,
    private val height: MutableState<SheetHeight>,
    private val panel: MutableState<Side>,
) {
    val sheet: SheetHeight get() = height.value
    val shown: Boolean get() = if (wide) open.value else sheet != SheetHeight.PEEK

    /** What the panel holds. */
    var side: Side
        get() = panel.value
        set(value) {
            panel.value = value
        }

    /** Brings the tutor into view. */
    fun show() {
        side = Side.TUTOR
        uncoverPanel()
    }

    private fun uncoverPanel() {
        if (wide) {
            open.value = true
        } else if (sheet == SheetHeight.PEEK) {
            height.value = SheetHeight.HALF
        }
    }

    fun toggle() {
        if (!shown) {
            uncoverPanel()
        } else if (wide) {
            open.value = false
        } else {
            height.value = SheetHeight.PEEK
        }
    }

    /** Opens in the new width what was open in the old one. */
    fun follow() {
        if (wide && sheet != SheetHeight.PEEK) {
            open.value = true
        } else if (!wide && open.value && sheet == SheetHeight.PEEK) {
            height.value = SheetHeight.HALF
        }
    }

    /** A narrow window has no room for the chat, the pages and the tools together. */
    fun uncover() {
        if (!wide) height.value = SheetHeight.PEEK
    }

    /** Shows the chat with the page still in sight above it. */
    fun beside() {
        side = Side.TUTOR
        if (wide) open.value = true else height.value = SheetHeight.HALF
    }

    fun resize(to: SheetHeight) {
        height.value = to
    }
}

/** The chat as a sheet under the page on a narrow window (UX spec 5.3): dragged or raised with its buttons. */
@Composable
internal fun ChatSheet(
    height: SheetHeight,
    onHeight: (SheetHeight) -> Unit,
    modifier: Modifier = Modifier,
    chat: @Composable (Modifier) -> Unit,
) {
    var dragged by remember { mutableFloatStateOf(0f) }
    Column(modifier) {
        Surface(tonalElevation = 3.dp) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .draggable(
                        rememberDraggableState { dragged += it },
                        Orientation.Vertical,
                        onDragStopped = {
                            if (dragged <= -DRAG_STEP) onHeight(height.step(1))
                            if (dragged >= DRAG_STEP) onHeight(height.step(-1))
                            dragged = 0f
                        },
                    ).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.sheet_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { onHeight(height.step(-1)) }, enabled = height != SheetHeight.PEEK) {
                    Text(stringResource(R.string.sheet_lower))
                }
                TextButton(onClick = { onHeight(height.step(1)) }, enabled = height != SheetHeight.FULL) {
                    Text(stringResource(R.string.sheet_raise))
                }
            }
        }
        if (height != SheetHeight.PEEK) chat(Modifier.weight(1f).fillMaxWidth())
    }
}
