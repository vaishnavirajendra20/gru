package com.gru.app.core.model

/** One study conversation. [documentId] stays null until documents exist (Part 3.1). */
data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val documentId: String? = null,
)

/** A message as kept; [position] orders messages within a conversation. */
data class StoredMessage(
    val id: String,
    val position: Int,
    val role: Role,
    val text: String,
    /** Who wrote a reply when not simply the local model: a cloud company's name, or [ON_DEVICE_FALLBACK]. */
    val source: String? = null,
) {
    companion object {
        const val ON_DEVICE_FALLBACK = "device-fallback"
    }
}

/**
 * Stands in for the messages up to [coveredUpTo] when they no longer fit the model's window. [byModel] is false when
 * the model could not summarise and the older messages were simply left out.
 */
data class SessionSummary(
    val text: String,
    val coveredUpTo: Int,
    val byModel: Boolean,
)
