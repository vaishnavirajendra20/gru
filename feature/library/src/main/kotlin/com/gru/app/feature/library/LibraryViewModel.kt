package com.gru.app.feature.library

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import com.gru.app.core.ingestion.DocumentImporter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val importer: DocumentImporter,
    ) : ViewModel() {
        val documents = importer.documents
        val status = importer.status

        init {
            importer.refresh()
        }

        /** [uri] comes from the system file picker; [fallback] is the title when the file has no name. */
        fun import(
            uri: Uri,
            fallback: String,
        ) {
            val resolver = context.contentResolver
            importer.import(nameOf(resolver, uri) ?: fallback) { resolver.openInputStream(uri) }
        }

        fun retry(id: String) {
            importer.retry(id)
        }

        fun remove(id: String) {
            importer.remove(id)
        }

        private fun nameOf(
            resolver: ContentResolver,
            uri: Uri,
        ): String? =
            resolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                ?.removeSuffix(".pdf")
                ?.takeIf { it.isNotBlank() }
    }
