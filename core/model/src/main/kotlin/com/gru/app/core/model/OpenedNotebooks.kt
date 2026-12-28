package com.gru.app.core.model

/** Which notebooks were opened lately, so that Home can put them first. */
interface OpenedNotebooks {
    /** The most recently opened first. */
    fun ids(): List<String>

    fun opened(id: String)
}
