package com.gru.app.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/*
 * Three layers, each made from the one above and none ever written back to it (plan Part 8.7): the strokes (the stroke
 * file), what was read from them ([Reading]) and what was made of that reading ([Interpretation]).
 */

enum class ReadingKind { TEXT, MATHS }

/** What is chosen for reading (plan T8.6.3). [strokeIds] are when the strokes were begun; empty means every stroke. */
data class HandwritingSelection(
    /** The drawings it is taken from. */
    val pages: List<String>,
    val strokeIds: List<Long> = emptyList(),
    val bounds: PageBox? = null,
)

/** One line as it was read. [corrected] is what the student says it says. */
data class ReadLine(
    /** When each of its strokes was begun, which is how a stroke is known again. */
    val strokes: List<Long>,
    val box: PageBox,
    /** Empty when nothing could be made out; it is never filled with a guess. */
    val read: String,
    /** 0 to 1, from the reader itself. */
    val confidence: Float,
    /** Character ranges of [read] the reader is unsure of. */
    val doubtful: List<IntRange> = emptyList(),
    val corrected: String? = null,
    val paragraph: Int = 0,
) {
    val text get() = corrected ?: read
}

/** One reading of some strokes. Reading again, or correcting, makes a new version; the old ones are kept. */
data class Reading(
    val id: String,
    val kind: ReadingKind,
    val lines: List<ReadLine>,
    /** Which reader made it, so that a better one can be told apart. */
    val reader: String,
    val createdAt: Long,
    /** True once the student has said this is what it says. Nothing is marked or checked before that. */
    val confirmed: Boolean = false,
) {
    val text get() = lines.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }
}

/** An explanation, check or summary made from one version of a reading. It is the app's words, not the student's. */
data class Interpretation(
    val id: String,
    val readingId: String,
    val action: StudyAction,
    val text: String,
    val createdAt: Long,
)

/** What has been read from one drawing and made of it. */
data class DrawingReadings(
    val readings: List<Reading> = emptyList(),
    val interpretations: List<Interpretation> = emptyList(),
)

/** The record file of one drawing. */
object DrawingReadingsJson {
    private const val ENDS = 2

    fun write(value: DrawingReadings): String =
        buildJsonObject {
            put("version", 1)
            put("readings", buildJsonArray { value.readings.forEach { add(reading(it)) } })
            put("interpretations", buildJsonArray { value.interpretations.forEach { add(interpretation(it)) } })
        }.toString()

    /** Throws [IllegalArgumentException] for text that is not such a file. */
    fun read(text: String): DrawingReadings {
        val root = Json.parseToJsonElement(text).jsonObject
        return DrawingReadings(
            root.list("readings").map { readingOf(it.jsonObject) },
            root.list("interpretations").map { interpretationOf(it.jsonObject) },
        )
    }

    private fun reading(value: Reading) =
        buildJsonObject {
            put("id", value.id)
            put("kind", value.kind.name)
            put("reader", value.reader)
            put("createdAt", value.createdAt)
            put("confirmed", value.confirmed)
            put("lines", buildJsonArray { value.lines.forEach { add(line(it)) } })
        }

    private fun readingOf(value: JsonObject) =
        Reading(
            value.text("id"),
            ReadingKind.valueOf(value.text("kind")),
            value.list("lines").map { lineOf(it.jsonObject) },
            value.text("reader"),
            value.getValue("createdAt").jsonPrimitive.long,
            value.text("confirmed").toBoolean(),
        )

    private fun line(value: ReadLine) =
        buildJsonObject {
            put("strokes", JsonArray(value.strokes.map(::JsonPrimitive)))
            put("box", JsonArray(listOf(value.box.left, value.box.top, value.box.right, value.box.bottom).map(::JsonPrimitive)))
            put("read", value.read)
            put("confidence", value.confidence)
            put("doubtful", JsonArray(value.doubtful.flatMap { listOf(it.first, it.last) }.map(::JsonPrimitive)))
            value.corrected?.let { put("corrected", it) }
            put("paragraph", value.paragraph)
        }

    private fun lineOf(value: JsonObject): ReadLine {
        val (left, top, right, bottom) = value.list("box").map { it.jsonPrimitive.float }
        return ReadLine(
            value.list("strokes").map { it.jsonPrimitive.long },
            PageBox(left, top, right, bottom),
            value.text("read"),
            value.getValue("confidence").jsonPrimitive.float,
            ranges(value.list("doubtful").map { it.jsonPrimitive.int }),
            value["corrected"]?.jsonPrimitive?.content,
            value.getValue("paragraph").jsonPrimitive.int,
        )
    }

    /** The ranges are stored flat, a first and a last each. */
    private fun ranges(ends: List<Int>) = ends.chunked(ENDS).map { it.first()..it.last() }

    private fun interpretation(value: Interpretation) =
        buildJsonObject {
            put("id", value.id)
            put("readingId", value.readingId)
            put("action", value.action.name)
            put("text", value.text)
            put("createdAt", value.createdAt)
        }

    private fun interpretationOf(value: JsonObject) =
        Interpretation(
            value.text("id"),
            value.text("readingId"),
            StudyAction.valueOf(value.text("action")),
            value.text("text"),
            value.getValue("createdAt").jsonPrimitive.long,
        )

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun JsonObject.list(name: String) = getValue(name).jsonArray
}
