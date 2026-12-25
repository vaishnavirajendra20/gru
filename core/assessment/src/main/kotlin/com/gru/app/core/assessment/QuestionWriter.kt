package com.gru.app.core.assessment

import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.reliability.StructuredGenerator

private val SPACES = Regex("\\W+")

/** What a request came to. [asked] minus the questions written is how many the selection could not give. */
data class Written(
    val questions: List<Question>,
    val asked: Int,
)

/**
 * Writes the questions of a test from its evidence. For each place the makers of the wanted kind are tried in turn;
 * the model comes first where it is used, and what is built from the passage itself covers for it.
 */
class QuestionWriter(
    private val makers: List<QuestionMaker>,
) {
    constructor(generator: StructuredGenerator) : this(makersWith(generator))

    suspend fun write(
        config: TestConfig,
        plan: EvidencePlan,
        onProgress: (Int) -> Unit = {},
    ): Written {
        val kinds = config.types.filter { type -> makers.any { it.type == type } }.sorted()
        val written = mutableListOf<Question>()
        val seen = mutableSetOf<String>()
        plan.perQuestion.forEachIndexed { index, evidence ->
            val slot = Slot(evidence, plan.perQuestion, config.from, index)
            // The kinds take turns; when one cannot use this passage the next is tried.
            val turns = kinds.indices.map { kinds[(it + index) % kinds.size] }
            first(turns, slot, seen)?.let { written += it.copy(id = "q${written.size + 1}") }
            onProgress(index + 1)
        }
        return Written(written, config.questionCount)
    }

    private suspend fun first(
        kinds: List<QuestionType>,
        slot: Slot,
        seen: MutableSet<String>,
    ): Question? {
        kinds.forEach { kind ->
            makers.filter { it.type == kind }.forEach { maker ->
                val question = maker.make(slot)
                if (question != null && seen.add(question.text.lowercase().replace(SPACES, ""))) return question
            }
        }
        return null
    }
}

internal fun makersWith(generator: StructuredGenerator): List<QuestionMaker> =
    listOf(
        FormulaMcq(),
        ModelMcq(generator),
        TermMcq(),
        TrueFalse(),
        TermDefinition(),
        ModelOpen(generator, QuestionType.SHORT, "a short-answer question about a reason or a relationship"),
        ReasonShort(),
        FormulaProblem(),
        ModelOpen(generator, QuestionType.LONG, "a long-answer question that needs several points"),
        Explain(),
        ModelOpen(generator, QuestionType.COMPARE, "a question that compares or contrasts two things"),
        Compare(),
        Labelling(),
        ModelScenario(generator),
        Classmate(),
    )
