package com.gru.app.core.memory

import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.Clock
import com.gru.app.core.common.IdGenerator
import com.gru.app.core.database.ConversationStore
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Role
import com.gru.app.core.model.SessionSummary
import com.gru.app.core.model.StoredMessage
import com.gru.app.core.reliability.PromptRef
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.StructuredGenerator

/** What to send the model for the next reply, and the summary that stands in for anything left out. */
data class SessionContext(
    val turns: List<ChatMessage>,
    val earlier: SessionSummary?,
)

/**
 * Keeps a conversation inside the model's window (plan section 4.1D): the newest messages as written, and a rolling
 * summary of the rest. When the model cannot summarise, the older messages are left out and the summary says so.
 */
class ContextBuilder(
    private val store: ConversationStore,
    private val provider: LanguageModelProvider,
    generator: StructuredGenerator,
    private val clock: Clock,
    private val ids: IdGenerator,
) {
    private val rolling = RollingSummary(generator)

    /** The last stored message is the student's turn being answered; it is always included. */
    suspend fun build(
        conversationId: String,
        systemPrompt: PromptRef,
        maxAnswerTokens: Int,
    ): SessionContext {
        var summary = store.summary(conversationId)
        val covered = summary?.coveredUpTo ?: 0
        var recent = answered(store.messages(conversationId).filter { it.position > covered })
        val window = provider.capabilities()?.contextLength
        if (window != null) {
            val budget = window - maxAnswerTokens - cost(Prompts.text(systemPrompt)) - SUMMARY_ROOM
            if (recent.sumOf { cost(it.text) } > budget) {
                // Down to half the budget, so that the next few turns do not each need a new summary.
                val keep = newestWithin(recent, budget / 2)
                val older = recent.dropLast(keep.size)
                if (older.isNotEmpty()) {
                    summary = fold(conversationId, summary, older, window)
                    recent = keep
                }
            }
        }
        return SessionContext(turnsFor(summary, recent), summary)
    }

    /** A question that never got a reply is left out, so the turns still alternate. */
    private fun answered(messages: List<StoredMessage>): List<StoredMessage> =
        messages.filterIndexed { index, message ->
            message.role != Role.USER || messages.getOrNull(index + 1)?.role != Role.USER
        }

    /** The longest tail that fits and starts with the student; at least the last message. */
    private suspend fun newestWithin(
        messages: List<StoredMessage>,
        budget: Int,
    ): List<StoredMessage> {
        var used = 0
        var start = messages.lastIndex
        for (index in messages.indices.reversed()) {
            used += cost(messages[index].text)
            if (used > budget) break
            if (messages[index].role == Role.USER) start = index
        }
        return messages.drop(start.coerceAtLeast(0))
    }

    private suspend fun fold(
        conversationId: String,
        previous: SessionSummary?,
        older: List<StoredMessage>,
        window: Int,
    ): SessionSummary {
        val before = previous?.text.orEmpty()
        val room = (window - RollingSummary.SUMMARY_TOKENS - SUMMARY_ROOM) * CHARS_PER_TOKEN
        val written = rolling.write(before, older, room.coerceAtLeast(0))
        val summary = SessionSummary(written ?: before, older.last().position, byModel = written != null)
        store.saveSummary(conversationId, ids.newId(), summary, clock.nowMillis())
        return summary
    }

    private fun turnsFor(
        summary: SessionSummary?,
        recent: List<StoredMessage>,
    ): List<ChatMessage> {
        val note =
            summary?.text?.takeIf { it.isNotEmpty() }?.let {
                ChatMessage(Role.SYSTEM, Prompts.text(Prompts.EARLIER_SUMMARY).replace("{summary}", it))
            }
        return listOfNotNull(note) + recent.map { ChatMessage(it.role, it.text) }
    }

    /** A failed count is treated as very large, so nothing overflows unnoticed. */
    private suspend fun cost(text: String): Int = ((provider.countTokens(text) as? AppResult.Ok)?.value ?: UNCOUNTED) + TOKENS_PER_TURN

    private companion object {
        /** Space kept for the summary itself. */
        const val SUMMARY_ROOM = 300
        const val CHARS_PER_TOKEN = 3
        const val TOKENS_PER_TURN = 8
        const val UNCOUNTED = 100_000
    }
}
