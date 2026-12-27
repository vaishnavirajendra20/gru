package com.gru.app.feature.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gru.app.core.model.AnnotationType
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.HighlightColour
import com.gru.app.core.model.PageAnnotation
import com.gru.app.core.model.SourceLink

private const val MOST_NOTE = 2000

/** The colour over highlighted words; see-through enough that the text under it stays readable. */
internal val HighlightColour.wash: Color
    get() =
        when (this) {
            HighlightColour.YELLOW -> Color(0x66FFD54F)
            HighlightColour.GREEN -> Color(0x6681C784)
            HighlightColour.BLUE -> Color(0x6664B5F6)
            HighlightColour.PINK -> Color(0x66F06292)
        }

/** The solid form, dark enough to see as a thin line on white paper. */
internal val HighlightColour.ink: Color
    get() =
        when (this) {
            HighlightColour.YELLOW -> Color(0xFFF9A825)
            HighlightColour.GREEN -> Color(0xFF2E7D32)
            HighlightColour.BLUE -> Color(0xFF1565C0)
            HighlightColour.PINK -> Color(0xFFC2185B)
        }

/** The colour is always named as well as shown. */
@get:StringRes
internal val HighlightColour.label: Int
    get() =
        when (this) {
            HighlightColour.YELLOW -> R.string.mark_yellow
            HighlightColour.GREEN -> R.string.mark_green
            HighlightColour.BLUE -> R.string.mark_blue
            HighlightColour.PINK -> R.string.mark_pink
        }

@get:StringRes
private val AnnotationType.label: Int
    get() =
        when (this) {
            AnnotationType.HIGHLIGHT -> R.string.mark_highlight
            AnnotationType.UNDERLINE -> R.string.mark_underline
            AnnotationType.NOTE -> R.string.mark_note
        }

@Composable
internal fun Swatch(colour: HighlightColour) {
    Box(Modifier.size(16.dp).background(colour.ink, CircleShape))
}

/** Reads, changes or removes one annotation; [onAsk] shows the chat with its words attached. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnnotationDialog(
    viewModel: ReaderViewModel,
    onAsk: () -> Unit,
) {
    val opened by viewModel.annotations.opened.collectAsStateWithLifecycle()
    val open = opened ?: return
    val annotation = open.annotation
    var note by rememberSaveable(annotation.id) { mutableStateOf(annotation.note) }
    var colour by rememberSaveable(annotation.id) { mutableStateOf(annotation.colour) }
    var sure by rememberSaveable(annotation.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = viewModel.annotations::close,
        // A stray tap outside must not lose a note being typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.mark_title, stringResource(annotation.type.label), annotation.page)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.mark_quote, annotation.text), fontStyle = FontStyle.Italic)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(MOST_NOTE) },
                    label = { Text(stringResource(R.string.mark_your_note)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightColour.entries.forEach {
                        FilterChip(it == colour, { colour = it }, { Text(stringResource(it.label)) }, leadingIcon = { Swatch(it) })
                    }
                }
                if (!open.fresh) {
                    Row {
                        TextButton(onClick = {
                            viewModel.chat.attach(annotation.text)
                            viewModel.annotations.save(note, colour)
                            onAsk()
                        }) { Text(stringResource(R.string.mark_ask)) }
                        // A written note cannot be got back, so it takes a second press.
                        TextButton(onClick = {
                            if (sure || annotation.note.isEmpty()) viewModel.annotations.delete() else sure = true
                        }) {
                            Text(stringResource(if (sure) R.string.mark_delete_sure else R.string.mark_delete))
                        }
                    }
                    TextButton(onClick = {
                        viewModel.annotations.save(note, colour)
                        val link = SourceLink(annotation.documentId, annotation.page, annotation.id)
                        viewModel.notes.offer(Saving(BlockKind.EXCERPT, annotation.text, link, note))
                    }) {
                        Text(stringResource(R.string.save_to_notebook))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.annotations.save(note, colour) },
                enabled = !open.fresh || note.isNotBlank(),
            ) { Text(stringResource(R.string.mark_save)) }
        },
        dismissButton = { TextButton(onClick = viewModel.annotations::close) { Text(stringResource(R.string.mark_cancel)) } },
    )
}

/** Every highlight, note and bookmark of the document, in page order; tapping one goes to it (plan T4.4.2). */
@Composable
internal fun AnnotationList(
    viewModel: ReaderViewModel,
    onClose: () -> Unit,
) {
    val file by viewModel.file.collectAsStateWithLifecycle()
    val all by viewModel.annotations.all.collectAsStateWithLifecycle()
    val bookmarks by viewModel.place.bookmarks.collectAsStateWithLifecycle()
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.mark_list), style = MaterialTheme.typography.titleMedium)
                if (all.isEmpty() && bookmarks.isEmpty()) Text(stringResource(R.string.mark_none))
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(bookmarks) { page ->
                        Text(
                            stringResource(R.string.mark_bookmarked, page),
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.goTo(page)
                                    onClose()
                                }.padding(vertical = 12.dp),
                        )
                        HorizontalDivider()
                    }
                    items(all, key = PageAnnotation::id) { annotation ->
                        val found = annotation.version >= file.version
                        Entry(annotation, found, {
                            // One that was not found has no place to go to, so it is opened instead.
                            if (found) viewModel.showBoxes(annotation.page, annotation.boxes) else viewModel.annotations.open(annotation)
                            onClose()
                        }) {
                            viewModel.annotations.open(annotation)
                            onClose()
                        }
                        HorizontalDivider()
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.reader_close)) }
            }
        }
    }
}

@Composable
private fun Entry(
    annotation: PageAnnotation,
    found: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(annotation.colour)
        Column(Modifier.weight(1f)) {
            val kind = stringResource(annotation.type.label)
            Text(stringResource(R.string.mark_title, kind, annotation.page), style = MaterialTheme.typography.labelMedium)
            Text(annotation.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (annotation.note.isNotEmpty()) {
                Text(annotation.note, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            if (!found) {
                Text(
                    stringResource(R.string.mark_not_found),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        TextButton(onClick = onEdit) { Text(stringResource(R.string.mark_edit)) }
    }
}
