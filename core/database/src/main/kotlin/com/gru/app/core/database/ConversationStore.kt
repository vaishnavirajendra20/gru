package com.gru.app.core.database

import android.content.Context
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.Role
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage

/** Conversations as the rest of the app sees them; no Room type crosses this boundary. */
interface ConversationStore {
    suspend fun create(conversation: Conversation)

    /** Most recently used first. */
    suspend fun conversations(): List<Conversation>

    suspend fun append(
        conversationId: String,
        messageId: String,
        role: Role,
        text: String,
        now: Long,
        source: String? = null,
    )

    suspend fun messages(conversationId: String): List<StoredMessage>

    suspend fun deleteMessage(messageId: String)

    suspend fun summary(conversationId: String): SessionSummary?

    /** Replaces any earlier summary of the conversation. */
    suspend fun saveSummary(
        conversationId: String,
        summaryId: String,
        summary: SessionSummary,
        now: Long,
    )

    /** Removes the conversation with its messages and summary. */
    suspend fun delete(conversationId: String)

    companion object {
        /** The store on the app's database. Call once per process. */
        fun open(context: Context): ConversationStore = RoomConversationStore(GruDatabase.shared(context).conversations())
    }
}

internal class RoomConversationStore(
    private val dao: ConversationDao,
) : ConversationStore {
    override suspend fun create(conversation: Conversation) =
        with(conversation) { dao.insert(ConversationEntity(id, documentId, title, updatedAt, updatedAt)) }

    override suspend fun conversations(): List<Conversation> =
        dao.conversations().map { Conversation(it.id, it.title, it.updatedAt, it.documentId) }

    override suspend fun append(
        conversationId: String,
        messageId: String,
        role: Role,
        text: String,
        now: Long,
        source: String?,
    ) = dao.append(MessageEntity(messageId, conversationId, role.name, text, null, 0, now, now, source))

    override suspend fun messages(conversationId: String): List<StoredMessage> =
        dao.messages(conversationId).map { StoredMessage(it.id, it.position, Role.valueOf(it.role), it.text, it.source) }

    override suspend fun deleteMessage(messageId: String) = dao.deleteMessage(messageId)

    override suspend fun summary(conversationId: String): SessionSummary? =
        dao.summary(conversationId)?.let { SessionSummary(it.text, it.coveredUpTo, it.byModel) }

    override suspend fun saveSummary(
        conversationId: String,
        summaryId: String,
        summary: SessionSummary,
        now: Long,
    ) = with(summary) { dao.save(SummaryEntity(summaryId, conversationId, text, coveredUpTo, byModel, now, now)) }

    override suspend fun delete(conversationId: String) = dao.delete(conversationId)
}
