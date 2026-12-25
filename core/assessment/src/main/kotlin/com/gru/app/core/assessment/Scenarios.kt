package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.StructuredGenerator

/**
 * A new situation written by the local model. It goes beyond the passage, so it is labelled; what a full answer needs
 * must still all be in the passage, which is the fairness check (T7.5.2).
 */
class ModelScenario(
    generator: StructuredGenerator,
) : QuestionMaker {
    override val type = QuestionType.SCENARIO
    private val open = ModelOpen(generator, type, "a new situation that uses the material", Prompts.QUESTION_SCENARIO)

    override suspend fun make(slot: Slot): Question? = open.make(slot.copy(level = Level.TRANSFER))?.copy(extension = true)
}

/** Judging someone else's claim: the passage's statement turned round, put in a classmate's mouth. */
class Classmate : QuestionMaker {
    override val type = QuestionType.SCENARIO

    override suspend fun make(slot: Slot): Question? {
        val (sentence, claim) =
            sentences(slot.text).firstNotNullOfOrNull { sentence -> falsified(sentence, slot.seed)?.let { sentence to it } }
                ?: return null
        val text = "While revising, a classmate says: \"$claim\" Are they right? Explain what you would tell them."
        val points = listOf(RubricPoint("No, that is not right"), RubricPoint(sentence))
        val question = written(slot.copy(level = Level.EVALUATION), type, text, points, sentence)
        return question.copy(
            rubric = question.rubric.copy(commonErrors = listOf(claim)),
            misconceptions = listOf(claim),
            extension = true,
        )
    }
}
