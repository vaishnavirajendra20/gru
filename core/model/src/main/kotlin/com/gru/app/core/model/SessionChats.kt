package com.gru.app.core.model

/** The chats of open files, kept while the app runs so that leaving a file does not lose them. */
class SessionChats {
    private val kept = mutableMapOf<String, List<Any>>()

    @Synchronized
    fun of(documentId: String): List<Any> = kept[documentId].orEmpty()

    @Synchronized
    fun keep(
        documentId: String,
        turns: List<Any>,
    ) {
        kept[documentId] = turns
    }

    @Synchronized
    fun forget(documentId: String) {
        kept.remove(documentId)
    }
}
