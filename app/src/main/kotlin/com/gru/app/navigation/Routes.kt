package com.gru.app.navigation

import android.net.Uri
import com.gru.app.feature.notebook.NOTEBOOK_ID
import com.gru.app.feature.notebook.PAGE_ID
import com.gru.app.feature.reader.DOCUMENT_ID
import com.gru.app.feature.reader.FIND

object Routes {
    const val HOME = "home"
    const val MODELS = "models"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
    const val ASK = "ask"
    const val TESTBOOK = "testbook"
    const val LIBRARY = "library"
    const val NOTEBOOKS = "notebooks"
    const val NOTEBOOK = "notebook/{$NOTEBOOK_ID}?$PAGE_ID={$PAGE_ID}"

    fun notebook(
        notebookId: String,
        pageId: String?,
    ) = "notebook/$notebookId" + pageId?.let { "?$PAGE_ID=$it" }.orEmpty()

    const val READER = "reader/{$DOCUMENT_ID}?$FIND={$FIND}"

    fun reader(
        documentId: String,
        find: String? = null,
    ) = "reader/$documentId" + find?.let { "?$FIND=${Uri.encode(it)}" }.orEmpty()
}
