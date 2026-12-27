package com.gru.app.feature.library

import android.graphics.Bitmap
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gru.app.core.ingestion.DocumentImporter
import com.gru.app.core.ingestion.ImportRequest
import com.gru.app.core.ingestion.Quad
import com.gru.app.core.ingestion.Scans
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** A scan in progress: the pages kept so far and, while one is being cut out, its photo. */
data class ScanState(
    val open: Boolean = false,
    val pages: List<String> = emptyList(),
    val photo: Bitmap? = null,
    val quad: Quad = Quad.FULL,
    val busy: Boolean = false,
    val failed: Boolean = false,
)

@HiltViewModel
class ScanViewModel
    @Inject
    constructor(
        private val scans: Scans,
        private val importer: DocumentImporter,
    ) : ViewModel() {
        private val shown = MutableStateFlow(ScanState())
        val state: StateFlow<ScanState> = shown.asStateFlow()

        init {
            viewModelScope.launch(Dispatchers.IO) {
                // A scan whose import failed can still be tried again, however old it is.
                val waiting =
                    importer.jobs.value.values
                        .flatMap { it.sources }
                scans.sweep(System.currentTimeMillis(), waiting.mapNotNull { it.toUri().lastPathSegment }.toSet())
            }
        }

        fun photographed(photo: File) {
            shown.update { it.copy(open = true, busy = true, failed = false) }
            viewModelScope.launch {
                val (bitmap, quad) =
                    withContext(Dispatchers.Default) {
                        val loaded = scans.load(photo)
                        // The camera's own copy is not needed once it is in memory.
                        photo.delete()
                        loaded to (loaded?.let(scans::detect) ?: Quad.FULL)
                    }
                shown.update { it.copy(photo = bitmap, quad = quad, busy = false, failed = bitmap == null) }
            }
        }

        fun adjust(quad: Quad) = shown.update { it.copy(quad = quad) }

        fun keepPage() {
            val current = shown.value
            val photo = current.photo ?: return
            shown.update { it.copy(busy = true, failed = false) }
            viewModelScope.launch {
                val saved = withContext(Dispatchers.IO) { scans.save(photo, current.quad, UUID.randomUUID().toString()) }
                shown.update {
                    if (saved == null) {
                        it.copy(busy = false, failed = true)
                    } else {
                        it.copy(busy = false, photo = null, pages = it.pages + Uri.fromFile(saved).toString())
                    }
                }
            }
        }

        fun discardPage() = shown.update { it.copy(photo = null, failed = false, open = it.pages.isNotEmpty()) }

        /** [name] is the title of the document, without an extension. */
        fun finish(name: String) {
            val pages = shown.value.pages
            if (pages.isNotEmpty()) importer.import(listOf(ImportRequest("$name.jpg", pages)))
            shown.value = ScanState()
        }

        fun cancel() {
            shown.value = ScanState()
        }
    }
