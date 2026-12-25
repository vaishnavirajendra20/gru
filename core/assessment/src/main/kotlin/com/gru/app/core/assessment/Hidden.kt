package com.gru.app.core.assessment

import com.gru.app.core.model.Question
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.TestPaper

/**
 * The question as a student may see it before submitting (T7.4.2): nothing that gives the answer away. The marks stay,
 * so that the student knows what the question is worth.
 */
fun Question.asAsked(): Question =
    copy(
        rubric = Rubric(rubric.points.map { RubricPoint("", it.marks, it.required) }),
        answerKey = "",
        sources = sources.map { it.copy(quote = "") },
        correct = null,
        rationales = emptyList(),
        concepts = emptyList(),
        alternatives = emptyList(),
        misconceptions = emptyList(),
    )

/** The rubrics of a test as text, for an educator to read and correct (T7.4 human review). */
fun rubricSheet(test: TestPaper): String =
    buildString {
        appendLine("# ${test.title}")
        test.questions.forEachIndexed { index, question ->
            appendLine()
            appendLine("## ${index + 1}. ${question.text} [${question.rubric.marks}]")
            question.options.forEachIndexed { at, option ->
                appendLine("- ${'A' + at}) $option${if (at == question.correct) " (key)" else ""}")
            }
            question.rubric.points.forEach {
                appendLine("- ${it.marks} mark${if (it.marks == 1) "" else "s"}${if (it.required) "" else ", optional"}: ${it.text}")
            }
            question.rubric.commonErrors.forEach { appendLine("- common error: $it") }
            question.sources.forEach { appendLine("- source: ${it.title}, page ${it.page}: ${it.quote}") }
            appendLine("- reviewer: ")
        }
    }
