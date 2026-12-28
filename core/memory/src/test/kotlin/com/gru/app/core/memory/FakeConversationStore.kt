package com.gru.app.core.memory

import com.gru.app.core.database.ConversationStore
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.Role
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage

/** The store in memory; the real one is tested on a device in `core/database`. */
internal class FakeConversationStore : ConversationStore {
    private val list = mutableListOf<Conversation>()
    private val messages = mutableMapOf<String, MutableList<StoredMessage>>()
    private val summaries = mutableMapOf<String, SessionSummary>()

    override suspend fun create(conversation: Conversation) {
        list.add(0, conversation)
    }

    override suspend fun conversations(): List<Conversation> = list.toList()

    override suspend fun append(
        conversationId: String,
        messageId: String,
        role: Role,
        text: String,
        now: Long,
        source: String?,
    ) {
        val all = messages.getOrPut(conversationId) { mutableListOf() }
        all += StoredMessage(messageId, (all.lastOrNull()?.position ?: 0) + 1, role, text, source)
    }

    override suspend fun messages(conversationId: String): List<StoredMessage> = messages[conversationId].orEmpty().toList()

    override suspend fun deleteMessage(messageId: String) {
        messages.values.forEach { all -> all.removeAll { it.id == messageId } }
    }

    override suspend fun summary(conversationId: String): SessionSummary? = summaries[conversationId]

    override suspend fun saveSummary(
        conversationId: String,
        summaryId: String,
        summary: SessionSummary,
        now: Long,
    ) {
        summaries[conversationId] = summary
    }

    override suspend fun delete(conversationId: String) {
        list.removeAll { it.id == conversationId }
        messages.remove(conversationId)
        summaries.remove(conversationId)
    }
}
