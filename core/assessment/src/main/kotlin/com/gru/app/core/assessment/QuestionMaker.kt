package com.gru.app.core.assessment

import com.gru.app.core.model.Difficulty
import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.SearchHit

/** What one question is to be made from. [all] is the whole selection; [seed] fixes every "random" choice. */
data class Slot(
    val evidence: SearchHit,
    val all: List<SearchHit>,
    val level: Level,
    val seed: Int,
) {
    val text get() = evidence.chunk.text
}

/** One way of writing a question; null when this passage cannot give a sound one that way. */
interface QuestionMaker {
    val type: QuestionType

    suspend fun make(slot: Slot): Question?
}

/** The writer gives each question its id and settles its difficulty afterwards. */
internal fun difficulty(
    level: Level,
    steps: Int = 1,
) = Difficulty(level, steps)
