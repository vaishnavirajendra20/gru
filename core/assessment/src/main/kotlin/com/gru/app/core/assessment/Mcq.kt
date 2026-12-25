package com.gru.app.core.assessment

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Role
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

private const val MCQ_SCHEMA =
    """{"type":"object","required":["question","options","correct"],"properties":{
    "question":{"type":"string"},"options":{"type":"array","items":{"type":"string"}},"correct":{"type":"integer"}}}"""
private const val SOLVE_SCHEMA = """{"type":"object","required":["answer"],"properties":{"answer":{"type":"string"}}}"""
private const val MCQ_TOKENS = 260
private const val SOLVE_TOKENS = 24

/** The right option's words must be this much the passage's own. */
private const val GROUNDED = 0.6
private const val OPTIONS = 4
private const val FEWEST_TERMS = 3

/** A question with its options put in an order that depends only on what they are. */
internal fun choice(
    slot: Slot,
    text: String,
    options: List<String>,
    correct: Int,
    rationales: List<String>,
    quote: String,
): Question {
    val order = options.indices.shuffled(Random(slot.seed + text.hashCode()))
    val answer = options[correct]
    return Question(
        id = "",
        type = QuestionType.MCQ,
        text = text,
        rubric = Rubric(listOf(RubricPoint(answer))),
        answerKey = answer,
        sources = listOf(sourceOf(slot.evidence, quote)),
        difficulty = difficulty(slot.level),
        options = order.map { options[it] },
        correct = order.indexOf(correct),
        rationales = order.map { rationales.getOrElse(it) { "" } },
        concepts = contentWords(answer).distinct(),
    )
}

/** The sentence of [text] that says most of [claim]. */
internal fun quoteFor(
    claim: String,
    text: String,
): String = sentences(text).maxByOrNull { support(claim, it) } ?: text

/**
 * The local model writes the question (T7.2.1). It is kept only if it passes the rule checks, rests on the passage, is
 * not a number nothing has computed, and a second pass that does not see the key picks the same option (T7.2.2).
 */
class ModelMcq(
    private val generator: StructuredGenerator,
) : QuestionMaker {
    override val type = QuestionType.MCQ

    override suspend fun make(slot: Slot): Question? {
        val source = PromptGuard.block("S1", UntrustedText(slot.text))
        val reply = ask(Prompts.QUESTION_MCQ, source, MCQ_SCHEMA, MCQ_TOKENS) ?: return null
        val text =
            reply
                .getValue("question")
                .jsonPrimitive.content
                .trim()
        val options = reply.getValue("options").jsonArray.map { it.jsonPrimitive.content.trim() }
        val correct = runCatching { reply.getValue("correct").jsonPrimitive.int }.getOrDefault(-1)
        if (mcqProblems(text, options, correct).isNotEmpty() || !sound(text, options[correct], slot.text)) return null
        val question = choice(slot, text, options, correct, emptyList(), quoteFor(options[correct], slot.text))
        return question.takeIf { solved(it, source) }
    }

    private fun sound(
        text: String,
        answer: String,
        passage: String,
    ): Boolean {
        val numeric = answer.any(Char::isDigit) && contentWords(answer).size <= 2
        return !numeric && support(answer, passage) >= GROUNDED && support(text, passage) > 0
    }

    private suspend fun solved(
        question: Question,
        source: String,
    ): Boolean {
        val options = question.options.mapIndexed { index, option -> "${'A' + index}) $option" }.joinToString("\n")
        val reply = ask(Prompts.QUESTION_SOLVE, "$source\n\n${question.text}\n$options", SOLVE_SCHEMA, SOLVE_TOKENS)
        val letter =
            reply
                ?.getValue("answer")
                ?.jsonPrimitive
                ?.content
                ?.trim()
                ?.firstOrNull()
                ?.uppercaseChar()
        return letter != null && letter - 'A' == question.correct
    }

    private suspend fun ask(
        prompt: com.gru.app.core.reliability.PromptRef,
        message: String,
        schema: String,
        tokens: Int,
    ) = (
        generator.generate(
            PromptSpec(
                systemPrompt = prompt,
                turns = listOf(ChatMessage(Role.USER, message)),
                maxTokens = tokens,
                preset = SamplingPreset.PRECISE,
                outputSchema = schema,
                shapeInPrompt = true,
            ),
            maxRetries = 1,
        ) as? Structured.Ok
    )?.value?.jsonObject
}

/**
 * Built from the passage itself, with no model: which of the selection's terms has this meaning. The wrong options are
 * the other terms defined nearby, the ones a student is likely to confuse with it.
 */
class TermMcq : QuestionMaker {
    override val type = QuestionType.MCQ

    override suspend fun make(slot: Slot): Question? {
        val here = definitions(slot.text)
        val target = here.getOrNull(Math.floorMod(slot.seed, here.size.coerceAtLeast(1))) ?: return null
        val all = (here + slot.all.flatMap { definitions(it.chunk.text) }).distinctBy { it.term }
        val wrong = all.filter { it.term != target.term }.shuffled(Random(slot.seed)).take(OPTIONS - 1)
        if (wrong.size < FEWEST_TERMS - 1) return null
        val meanings = listOf(target) + wrong
        val question = "Which term is meant by: \"${target.meaning}\"?"
        if (mcqProblems(question, meanings.map { it.term }, 0).isNotEmpty()) return null
        val why = meanings.map { "${it.term.replaceFirstChar(Char::uppercase)} is ${it.meaning}." }
        return choice(slot.copy(level = Level.RECALL), question, meanings.map { it.term }, 0, why, target.sentence)
    }
}
