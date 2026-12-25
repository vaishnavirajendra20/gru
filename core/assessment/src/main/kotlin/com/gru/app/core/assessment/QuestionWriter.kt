package com.gru.app.core.assessment

import com.gru.app.core.model.Level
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
        // A kind that cannot reach the levels asked for is left out: a short set is better than a wrong one.
        val kinds =
            config.types
                .filter { type -> makers.any { it.type == type } && type.reaches(config.from, config.to) }
                .sorted()
        if (kinds.isEmpty()) return Written(emptyList(), config.questionCount)
        val written = mutableListOf<Question>()
        val seen = mutableSetOf<String>()
        val terms = plan.perQuestion.flatMap { definitions(it.chunk.text) }
        plan.perQuestion.forEachIndexed { index, evidence ->
            val slot = Slot(evidence, plan.perQuestion, target(config, index, plan.perQuestion.size), index)
            first(turns(kinds, slot), slot, config.from..config.to, seen)?.let { written += it.withPrerequisites(terms) }
            onProgress(index + 1)
        }
        val inOrder = ordered(written, config.mode).mapIndexed { index, question -> question.copy(id = "q${index + 1}") }
        return Written(inOrder, config.questionCount)
    }

    /** The levels asked for, spread evenly from the first question to the last. */
    private fun target(
        config: TestConfig,
        index: Int,
        count: Int,
    ): Level {
        val span = config.to.ordinal - config.from.ordinal + 1
        return Level.entries[config.from.ordinal + index * span / count]
    }

    /** The kinds in the order to try them: those that reach this place's level first, each group taking turns. */
    private fun turns(
        kinds: List<QuestionType>,
        slot: Slot,
    ): List<QuestionType> = kinds.indices.map { kinds[(it + slot.seed) % kinds.size] }.sortedBy { !it.reaches(slot.level, slot.level) }

    private suspend fun first(
        kinds: List<QuestionType>,
        slot: Slot,
        wanted: ClosedRange<Level>,
        seen: MutableSet<String>,
    ): Question? {
        kinds.forEach { kind ->
            makers.filter { it.type == kind }.forEach { maker ->
                val question = maker.make(slot)?.takeIf { it.difficulty.level in wanted }
                if (question != null && seen.add(question.text.lowercase().replace(SPACES, ""))) return question
            }
        }
        return null
    }
}

/**
 * For each kind what is built from the passage comes first: in the Stage 7 run it was right far more often and
 * instant (D-081). The model writes where the passage's wording gives nothing to build from.
 */
internal fun makersWith(generator: StructuredGenerator): List<QuestionMaker> =
    listOf(
        FormulaMcq(),
        TermMcq(),
        ModelMcq(generator),
        TrueFalse(),
        TermDefinition(),
        ReasonShort(),
        ModelOpen(generator, QuestionType.SHORT, "a short-answer question about a reason or a relationship"),
        FormulaProblem(),
        Explain(),
        ModelOpen(generator, QuestionType.LONG, "a long-answer question that needs several points"),
        Compare(),
        ModelOpen(generator, QuestionType.COMPARE, "a question that compares or contrasts two things"),
        Labelling(),
        Classmate(),
        ModelScenario(generator),
    )
