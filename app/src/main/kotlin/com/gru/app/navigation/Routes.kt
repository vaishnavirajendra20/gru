package com.gru.app.navigation

import com.gru.app.feature.reader.DOCUMENT_ID

object Routes {
    const val HELLO = "hello"
    const val MODELS = "models"
    const val ASK = "ask"
    const val LIBRARY = "library"
    const val READER = "reader/{$DOCUMENT_ID}"

    fun reader(documentId: String) = "reader/$documentId"
}
