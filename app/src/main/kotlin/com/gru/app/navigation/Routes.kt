package com.gru.app.navigation

import android.net.Uri
import com.gru.app.feature.reader.DOCUMENT_ID
import com.gru.app.feature.reader.FIND

object Routes {
    const val HOME = "home"
    const val MODELS = "models"
    const val ASK = "ask"
    const val LIBRARY = "library"
    const val READER = "reader/{$DOCUMENT_ID}?$FIND={$FIND}"

    fun reader(
        documentId: String,
        find: String? = null,
    ) = "reader/$documentId" + find?.let { "?$FIND=${Uri.encode(it)}" }.orEmpty()
}
