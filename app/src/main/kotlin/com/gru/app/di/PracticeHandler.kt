package com.gru.app.di

import com.gru.app.core.aiapi.WritingModel
import com.gru.app.core.assessment.EvidencePlan
import com.gru.app.core.assessment.QuestionWriter
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.TestConfig
import com.gru.app.core.reliability.StructuredGenerator
import com.gru.app.core.retrieval.GroundedResult
import com.gru.app.core.teaching.ActionContext
import com.gru.app.core.teaching.ActionEvent
import com.gru.app.core.teaching.ActionHandler
import com.gru.app.core.teaching.HintLadder
import com.gru.app.core.teaching.ownPassage
import kotlinx.coroutines.flow.flow

private const val QUESTIONS = 3
private const val NONE = "No sound practice question could be made from this writing."

/**
 * Practice from the student's own writing (plan T8.8.2): an equation is varied by rule; anything else goes to the
 * question writer of the Testbook, which keeps only questions it can back from the words.
 */
private val WORDS = Regex("""\p{L}{4,}""")
private const val MOST_WORDS_IN_A_PROBLEM = 2

/** "Solve 2x + 3 = 7" is a problem to vary; a sentence that happens to hold "F = ma" is not. */
private fun isProblem(line: String) = WORDS.findAll(line).count() <= MOST_WORDS_IN_A_PROBLEM

class PracticeHandler(
    private val generator: StructuredGenerator,
    private val writer: WritingModel,
) : ActionHandler {
    override fun handle(context: ActionContext) =
        flow {
            val request = context.request
            val equation = request.text.lineSequence().firstOrNull { '=' in it && isProblem(it) }
            val similar = equation?.let { HintLadder.similar(it) }
            val text =
                if (similar != null) {
                    "Try this one: $similar"
                } else {
                    val passage = ownPassage(request.source, request.text)
                    val config = TestConfig(emptyList(), QUESTIONS, QuestionType.entries.toSet())
                    val plan = EvidencePlan(List(QUESTIONS) { passage }, 1, 1)
                    val written = writer.use { QuestionWriter(generator).write(config, plan) }
                    written.questions
                        .mapIndexed { i, question -> "${i + 1}. ${question.text}" }
                        .joinToString("\n")
                        .ifEmpty { NONE }
                }
            emit(ActionEvent.Done(GroundedResult.Guided(text, 0)))
        }
}
