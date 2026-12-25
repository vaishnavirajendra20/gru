package com.gru.app.feature.notebook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.common.AppResult
import com.gru.app.core.database.NoteBlockStore
import com.gru.app.core.database.NotebookStore
import com.gru.app.core.handwriting.HandwritingRecords
import com.gru.app.core.handwriting.Transcriber
import com.gru.app.core.model.AppError
import com.gru.app.core.model.BlockKind
import com.gru.app.core.model.InkSheet
import com.gru.app.core.model.Reading
import com.gru.app.core.model.ReadingKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What was read from one drawing; [page] is the notebook page it is on, counted from 1. */
data class ReadDrawing(
    val key: HandwritingRecords.Key,
    val page: Int,
    val reading: Reading,
)

/** What the reading panel shows. */
data class ReadingState(
    /** Lines read and lines to read, while reading. */
    val busy: Pair<Int, Int>? = null,
    /** The newest version of each drawing's reading: the open drawing, or every drawing of the notebook. */
    val drawings: List<ReadDrawing> = emptyList(),
    val error: AppError? = null,
) {
    val confirmed get() = drawings.isNotEmpty() && drawings.all { it.reading.confirmed }
}

/** Reads drawings when the student asks (plan Parts 8.3 and 8.6), and keeps what they say it says. */
@HiltViewModel
class ReadingViewModel
    @Inject
    constructor(
        private val transcriber: Transcriber,
        private val records: HandwritingRecords,
        private val notebooks: NotebookStore,
        private val blocks: NoteBlockStore,
        private val ink: InkStore,
    ) : ViewModel() {
        private val state = MutableStateFlow(ReadingState())
        val shown: StateFlow<ReadingState> = state.asStateFlow()
        private var work: Job? = null
        private var drawing: HandwritingRecords.Key? = null

        fun open(key: HandwritingRecords.Key) {
            if (key == drawing) return
            cancel()
            drawing = key
            viewModelScope.launch {
                val last = withContext(Dispatchers.IO) { records.of(key).readings.lastOrNull() }
                state.value = ReadingState(drawings = listOfNotNull(last?.let { ReadDrawing(key, 0, it) }))
            }
        }

        /** Reads [chosen] strokes of the open drawing, or all of it when null. */
        fun read(
            sheet: InkSheet,
            kind: ReadingKind,
            chosen: Set<Int>?,
        ) {
            val key = drawing ?: return
            run(kind) { listOf(Triple(key, 0, sheet to chosen)) }
        }

        /** Reads every drawing on every page of this notebook. */
        fun readAll(kind: ReadingKind) {
            val notebook = drawing?.notebookId ?: return
            run(kind) {
                notebooks.pages(notebook).first().flatMapIndexed { index, page ->
                    blocks.of(page.id).filter { it.kind == BlockKind.INK }.mapNotNull { block ->
                        val sheet = block.image?.let { ink.load(it) }?.takeIf { it.strokes.isNotEmpty() }
                        sheet?.let { Triple(HandwritingRecords.Key(notebook, block.id), index + 1, it to null) }
                    }
                }
            }
        }

        private fun run(
            kind: ReadingKind,
            sheets: suspend () -> List<Triple<HandwritingRecords.Key, Int, Pair<InkSheet, Set<Int>?>>>,
        ) {
            work?.cancel()
            work =
                viewModelScope.launch {
                    state.update { it.copy(busy = 0 to 0, error = null) }
                    val read = mutableListOf<ReadDrawing>()
                    for ((key, page, what) in sheets()) {
                        val result =
                            transcriber.read(what.first, kind, what.second) { done, of ->
                                state.update { it.copy(busy = done to of) }
                            }
                        when (result) {
                            is AppResult.Err -> {
                                state.update { it.copy(busy = null, error = result.error) }
                                return@launch
                            }

                            is AppResult.Ok -> {
                                withContext(Dispatchers.IO) { records.add(key, result.value) }
                                read += ReadDrawing(key, page, result.value)
                            }
                        }
                    }
                    state.value = ReadingState(drawings = read)
                }
        }

        fun cancel() {
            work?.cancel()
            state.update { it.copy(busy = null) }
        }

        /** What the student typed over line [index] of drawing [at]; kept once they confirm. */
        fun correct(
            at: Int,
            index: Int,
            text: String,
        ) = state.update { now ->
            val drawings =
                now.drawings.mapIndexed { i, one ->
                    if (i != at) return@mapIndexed one
                    val lines = one.reading.lines.mapIndexed { l, line -> if (l == index) line.copy(corrected = text) else line }
                    one.copy(reading = one.reading.copy(lines = lines, confirmed = false))
                }
            now.copy(drawings = drawings)
        }

        /** The student says this is what it says. Kept as a new version; what was read first stays. */
        fun confirm() {
            val confirmed = state.value.drawings.map { it.copy(reading = it.reading.copy(confirmed = true)) }
            state.update { it.copy(drawings = confirmed) }
            viewModelScope.launch(Dispatchers.IO) { confirmed.forEach { records.add(it.key, it.reading) } }
        }

        /** Deletes what was read, and what was made of it. The handwriting stays. */
        fun delete() {
            val gone = state.value.drawings
            state.update { ReadingState() }
            viewModelScope.launch(Dispatchers.IO) { gone.forEach { records.remove(it.key, it.reading.id) } }
        }
    }
