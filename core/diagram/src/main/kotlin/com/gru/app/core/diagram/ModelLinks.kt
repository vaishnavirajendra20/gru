package com.gru.app.core.diagram

import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation
import com.gru.app.core.model.Role
import com.gru.app.core.model.UntrustedText
import com.gru.app.core.reliability.PromptGuard
import com.gru.app.core.reliability.PromptSpec
import com.gru.app.core.reliability.Prompts
import com.gru.app.core.reliability.SamplingPreset
import com.gru.app.core.reliability.Structured
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val TOKENS = 400
private const val MOST_PASSAGES = 6
private const val QUOTE = 240
private const val SCHEMA =
    """{"type":"object","required":["links"],"properties":{"links":{"type":"array","maxItems":12,"items":
    {"type":"object","required":["from","relation","to","quote"],"properties":{
    "from":{"type":"string","minLength":2,"maxLength":60},
    "relation":{"type":"string","enum":["is_a","part_of","causes","precedes","compares","depends_on"]},
    "to":{"type":"string","minLength":2,"maxLength":60},
    "quote":{"type":"string","maxLength":400}}}}}}"""

private val SPACES = Regex("\\s+")

private fun flat(text: String) = text.replace(SPACES, " ").trim().lowercase()

/**
 * A link the model proposes is kept only when its sentence is in the passage and names both ends; anything else it
 * says is dropped (plan T9.2.4). It is marked as the app's reading, not the file's words, and a cause without causal
 * wording becomes merely "related".
 */
internal fun checked(
    reply: JsonObject,
    passage: Passage,
): List<Found> =
    reply.getValue("links").jsonArray.mapNotNull { item ->
        val row = item.jsonObject

        fun of(name: String) =
            row
                .getValue(name)
                .jsonPrimitive.content
                .trim()
        val from = of("from")
        val to = of("to")
        val quote = flat(of("quote"))
        val there = quote.isNotEmpty() && quote in flat(passage.text) && flat(from) in quote && flat(to) in quote
        if (!there || key(from) == key(to)) return@mapNotNull null
        val said = Relation.valueOf(of("relation").uppercase())
        val relation = if (said == Relation.CAUSES && !statesCause(quote)) Relation.RELATED else said
        val source = DiagramSource(passage.documentId, passage.page, passage.chunkId, of("quote").take(QUOTE))
        Found(from, relation, to, source, Origin.AI_INFERENCE, confidence = 0.5f)
    }

/** Asks the local model, one passage at a time, for links the rules did not read (plan T9.1.1, T9.2.3). */
class ModelLinks(
    private val generator: StructuredGenerator,
) {
    suspend fun read(
        passages: List<Passage>,
        onPassage: (Int) -> Unit = {},
    ): List<Found> =
        passages.take(MOST_PASSAGES).flatMapIndexed { index, passage ->
            val spec =
                PromptSpec(
                    systemPrompt = Prompts.DIAGRAM_LINKS,
                    turns = listOf(ChatMessage(Role.USER, PromptGuard.block("S1", UntrustedText(passage.text)))),
                    maxTokens = TOKENS,
                    preset = SamplingPreset.PRECISE,
                    outputSchema = SCHEMA,
                    shapeInPrompt = true,
                )
            val reply = generator.generate(spec, maxRetries = 1) as? Structured.Ok
            onPassage(index + 1)
            reply?.let { checked(it.value, passage) }.orEmpty()
        }
}

/** Adds what the model read to what the rules read; where both say a thing, the rules' version stays. */
fun Extraction.with(more: List<Found>): Extraction {
    val known = links.map { key(it.from) to key(it.to) }.toSet()
    val added = more.filter { (key(it.from) to key(it.to)) !in known && (key(it.to) to key(it.from)) !in known }
    val names = ideas.map { key(it.term) }.toSet()
    val extra =
        added
            .flatMap { link -> listOf(link.from to link.source, link.to to link.source) }
            .filter { key(it.first) !in names }
            .distinctBy { key(it.first) }
            .map { Idea(it.first, null, listOf(it.second)) }
    return Extraction(ideas + extra, links + added)
}
