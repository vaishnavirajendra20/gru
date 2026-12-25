package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint

private const val FEWEST_SENTENCES = 3
private const val MOST_POINTS = 5
private const val REQUIRED = 2
private const val PROBLEM_MARKS = 2
private const val PROBLEM_STEPS = 3
private val PARTS = Regex("^(?:(?:A|An|The) )?(.{2,60}?) (?:consists of|is made up of|has the following parts:?) (.+?)[.]?$")
private val LIST_BREAK = Regex(",\\s*(?:and\\s+)?|\\s+and\\s+")
private val ARTICLE = Regex("^(?:a|an|the)\\s+", RegexOption.IGNORE_CASE)

/** What an answer is likely to get wrong: the statements turned round, to be pointed out when an answer makes them. */
private fun slips(points: List<String>): List<String> = points.mapIndexedNotNull { index, point -> falsified(point, index) }

private fun rubric(
    points: List<String>,
    required: Int,
) = Rubric(points.mapIndexed { index, point -> RubricPoint(point, required = index < required) }, slips(points))

/** A long answer on what the passage is about. The first points are required, the rest add marks. */
class Explain : QuestionMaker {
    override val type = QuestionType.LONG

    override suspend fun make(slot: Slot): Question? {
        val points = sentences(slot.text).take(MOST_POINTS)
        if (points.size < FEWEST_SENTENCES) return null
        val topic =
            slot.evidence.chunk.heading
                ?: definitions(slot.text).firstOrNull()?.term
                ?: return null
        val base =
            written(
                slot.copy(level = Level.ANALYSIS),
                type,
                "Explain $topic in your own words, giving the main points.",
                emptyList(),
                points.first(),
            )
        return base.copy(
            rubric = rubric(points, REQUIRED),
            answerKey = points.joinToString("\n"),
            concepts = points.flatMap { contentWords(it) }.distinct(),
            difficulty = difficulty(Level.ANALYSIS, points.size),
        )
    }
}

/** Two terms of the selection side by side. */
class Compare : QuestionMaker {
    override val type = QuestionType.COMPARE

    override suspend fun make(slot: Slot): Question? {
        val here = definitions(slot.text)
        val first = here.firstOrNull() ?: return null
        val second = here.drop(1).firstOrNull { it.term != first.term } ?: return null
        val points = listOf(first, second).map { "${it.term.replaceFirstChar(Char::uppercase)} is ${it.meaning}" }
        val question =
            written(
                slot.copy(level = Level.ANALYSIS),
                type,
                "Compare ${first.term} and ${second.term}: say what each is and how they differ.",
                points.map { RubricPoint(it) },
                first.sentence,
            )
        // Each turned the other way round: the likeliest mix-up.
        val swapped = listOf("${first.term} is ${second.meaning}", "${second.term} is ${first.meaning}")
        return question.copy(rubric = question.rubric.copy(commonErrors = swapped), difficulty = difficulty(Level.ANALYSIS, 2))
    }
}

/** A step-by-step problem on a relation the passage states; the value comes from the maths engine. */
class FormulaProblem : QuestionMaker {
    override val type = QuestionType.PROBLEM

    override suspend fun make(slot: Slot): Question? {
        val formula = formulaIn(slot.text) ?: return null
        // A different pair of numbers from the multiple-choice form of the same relation.
        val (a, b, value) = formula.worked(slot.seed + 1) ?: return null
        val text =
            "Calculate ${formula.name(formula.result)} when ${formula.name(formula.left)} = $a and " +
                "${formula.name(formula.right)} = $b. Show your working."
        val points = listOf(RubricPoint(formula.written), RubricPoint(value, PROBLEM_MARKS))
        return written(slot.copy(level = Level.APPLICATION), type, text, points, formula.sentence).copy(
            answerKey = "${formula.written}; ${formula.result} = $a ${if (formula.divides) "/" else "*"} $b = $value",
            difficulty = difficulty(Level.APPLICATION, PROBLEM_STEPS),
        )
    }
}

/** The named parts of a thing. There is no picture: figures are not read yet, so the parts are asked for in words. */
class Labelling : QuestionMaker {
    override val type = QuestionType.LABELLING

    override suspend fun make(slot: Slot): Question? {
        val (sentence, found) =
            sentences(slot.text).firstNotNullOfOrNull { sentence -> PARTS.find(sentence)?.let { sentence to it } } ?: return null
        val (thing, list) = found.destructured
        val parts = list.split(LIST_BREAK).map { it.replace(ARTICLE, "").trim() }.filter(String::isNotEmpty)
        if (parts.size < 2) return null
        val text = "Name the labelled parts you would draw on a diagram of a ${thing.lowercase()}."
        return written(slot.copy(level = Level.RECALL), type, text, parts.map { RubricPoint(it) }, sentence)
    }
}
