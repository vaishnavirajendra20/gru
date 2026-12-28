package com.gru.app.navigation

import android.net.Uri
import com.gru.app.feature.diagram.DIAGRAM_ID
import com.gru.app.feature.notebook.NOTEBOOK_ID
import com.gru.app.feature.notebook.PAGE_ID
import com.gru.app.feature.reader.DOCUMENT_ID
import com.gru.app.feature.reader.FIND

/** How many ideas a new diagram could not fit. */
const val LEFT_OUT = "leftOut"

object Routes {
    const val HOME = "home"
    const val MODELS = "models"
    const val CLOUD = "cloud"
    const val MEMORY = "memory"
    const val BACKUP = "backup"
    const val PROGRESS = "progress"
    const val REVISION = "revision"
    const val FILES = "files"
    const val SETTINGS = "settings"
    const val ASK = "ask"
    const val TESTBOOK = "testbook"
    const val LIBRARY = "library"
    const val DIAGRAMS = "diagrams"
    const val DIAGRAM = "diagram/{$DIAGRAM_ID}?$LEFT_OUT={$LEFT_OUT}"

    fun diagram(
        id: String,
        leftOut: Int,
    ) = "diagram/$id?$LEFT_OUT=$leftOut"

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
