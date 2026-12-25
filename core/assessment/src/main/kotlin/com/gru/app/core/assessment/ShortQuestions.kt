package com.gru.app.core.assessment

import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint

/** "What is meant by X?", with the passage's own definition as the key. */
class TermDefinition : QuestionMaker {
    override val type = QuestionType.DEFINITION

    override suspend fun make(slot: Slot): Question? {
        val found = definitions(slot.text)
        val target = found.getOrNull(Math.floorMod(slot.seed, found.size.coerceAtLeast(1))) ?: return null
        val point = RubricPoint("${target.term.replaceFirstChar(Char::uppercase)} is ${target.meaning}")
        return written(slot.copy(level = Level.RECALL), type, "What is meant by ${target.term}?", listOf(point), target.sentence)
    }
}

private val REASON = Regex("^(.{15,}?),? (?:because|since) (.{8,}?)[.!]?$", RegexOption.IGNORE_CASE)

/** A sentence that gives a reason becomes a question that asks for it. */
class ReasonShort : QuestionMaker {
    override val type = QuestionType.SHORT

    override suspend fun make(slot: Slot): Question? {
        val (sentence, found) =
            sentences(slot.text).firstNotNullOfOrNull { sentence -> REASON.find(sentence)?.let { sentence to it } } ?: return null
        val (claim, reason) = found.destructured
        val text = "Explain why this is so: \"${claim.trim()}\"."
        val point = RubricPoint(reason.replaceFirstChar(Char::uppercase))
        return written(slot.copy(level = Level.UNDERSTANDING), type, text, listOf(point), sentence)
    }
}

/** Words whose exchange turns a true statement into a false one. */
private val OPPOSITES =
    listOf(
        "increases" to "decreases",
        "increase" to "decrease",
        "towards" to "away from",
        "loss" to "gain",
        "donor" to "acceptor",
        "the same" to "a different",
        "larger" to "smaller",
        "higher" to "lower",
        "lower" to "higher",
        "greater" to "smaller",
        "completely" to "only partly",
        "positive" to "negative",
        "denser" to "less dense",
        "stays constant" to "keeps changing",
        "is constant" to "keeps changing",
    )

/** [sentence] made false by exchanging one word, or null when no exchange is safe. */
fun falsified(
    sentence: String,
    seed: Int,
): String? {
    val words = (OPPOSITES + OPPOSITES.map { it.second to it.first }).distinctBy { it.first }
    val possible =
        words.filter { (from, _) -> Regex("\\b$from\\b").findAll(sentence).count() == 1 }
    val (from, to) = possible.getOrNull(Math.floorMod(seed, possible.size.coerceAtLeast(1))) ?: return null
    return sentence.replace(Regex("\\b$from\\b"), to)
}

/**
 * A statement of the passage, sometimes with one word turned round. A mark for the choice and one for saying why,
 * which is what the passage's own sentence says (T7.3.1).
 */
class TrueFalse : QuestionMaker {
    override val type = QuestionType.TRUE_FALSE

    override suspend fun make(slot: Slot): Question? {
        val all = statements(slot.text)
        val sentence = all.getOrNull(Math.floorMod(slot.seed, all.size.coerceAtLeast(1))) ?: return null
        val changed = falsified(sentence, slot.seed).takeIf { slot.seed % 2 == 0 }
        val answer = if (changed == null) "True" else "False"
        return Question(
            id = "",
            type = type,
            text = "True or false, and why: \"${changed ?: sentence}\"",
            rubric = Rubric(listOf(RubricPoint(answer), RubricPoint(sentence, required = false))),
            answerKey = "$answer. $sentence",
            sources = listOf(sourceOf(slot.evidence, sentence)),
            difficulty = difficulty(Level.UNDERSTANDING),
            options = listOf("True", "False"),
            correct = if (changed == null) 0 else 1,
            concepts = contentWords(sentence).distinct(),
            misconceptions = listOfNotNull(changed),
        )
    }
}
