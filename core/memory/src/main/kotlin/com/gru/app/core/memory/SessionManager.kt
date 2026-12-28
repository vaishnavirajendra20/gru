package com.gru.app.core.memory

import com.gru.app.core.common.Clock
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.model.Conversation
import com.gru.app.core.model.Role
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage

/** A conversation as it is shown: every message, and the summary if the model no longer sees all of them. */
data class Session(
    val messages: List<StoredMessage>,
    val earlier: SessionSummary?,
)

/** Start, resume, list, clear and export conversations. The database is the only source of truth. */
class SessionManager(
    private val store: ConversationStore,
    private val clock: Clock,
    private val ids: IdGenerator,
) {
    /** Most recently used first. */
    suspend fun conversations(): List<Conversation> = store.conversations()

    /** A new conversation, named after what was first asked. */
    suspend fun start(firstQuestion: String): Conversation {
        val title = firstQuestion.trim().replace(WHITESPACE, " ").take(TITLE_CHARS)
        return Conversation(ids.newId(), title, clock.nowMillis()).also { store.create(it) }
    }

    suspend fun session(conversationId: String): Session = Session(store.messages(conversationId), store.summary(conversationId))

    suspend fun add(
        conversationId: String,
        role: Role,
        text: String,
        source: String? = null,
    ) = store.append(conversationId, ids.newId(), role, text, clock.nowMillis(), source)

    /** Before answering the same question again. Does nothing if the last message is the student's. */
    suspend fun dropLastReply(conversationId: String) {
        val last = store.messages(conversationId).lastOrNull()
        if (last?.role == Role.ASSISTANT) store.deleteMessage(last.id)
    }

    suspend fun clear(conversationId: String) = store.delete(conversationId)

    /** Plain text of the whole conversation, for a file the student chooses. */
    suspend fun export(conversationId: String): String {
        val title =
            store
                .conversations()
                .firstOrNull { it.id == conversationId }
                ?.title
                .orEmpty()
        val body =
            store.messages(conversationId).joinToString("\n\n") {
                "${if (it.role == Role.USER) "You" else "Model"}: ${it.text}"
            }
        return "$title\n\nExported from Gru. Answers come from an on-device model and may be wrong.\n\n$body\n"
    }

    private companion object {
        const val TITLE_CHARS = 60
        val WHITESPACE = Regex("\\s+")
    }
}
