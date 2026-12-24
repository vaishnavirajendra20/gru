package com.gru.app.core.teaching

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** How the student wants to be taught (plan T5.2.3). [id] names its rules in the teaching library. */
enum class TeachingMode(
    val id: String,
) {
    LEARN_WITH_ME("learn-with-me"),
    EXPLAIN_CLEARLY("explain-clearly"),
    PRACTICE("practice"),
    EXAM_PRACTICE("exam-practice"),
    QUICK_ANSWER("quick-answer"),
    DEEP_DIVE("deep-dive"),
    ;

    companion object {
        /** What a student who has chosen nothing gets. */
        val DEFAULT = EXPLAIN_CLEARLY

        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** A mode's rules. [revealAtLevel] is the hint level from which a full solution is given without being asked for. */
data class ModeRules(
    val hintFirst: Boolean,
    val reveal: String,
    val revealAtLevel: Int,
    val checkAfter: Boolean,
    /** Added to the request to the model; empty when the mode asks nothing of the wording. */
    val guidance: String,
)

/** The teaching rules that ship with the app. They are read, never written. */
object TeachingLibrary {
    private val modes: Map<TeachingMode, ModeRules> by lazy {
        read("rules/modes-v1.json").getValue("modes").jsonArray.associate { element ->
            val mode = element.jsonObject

            fun text(key: String) = mode.getValue(key).jsonPrimitive
            TeachingMode.of(text("id").content) to
                ModeRules(
                    text("hintFirst").boolean,
                    text("reveal").content,
                    text("revealAtLevel").int,
                    text("checkAfter").boolean,
                    text("guidance").content,
                )
        }
    }

    fun rules(mode: TeachingMode): ModeRules = modes.getValue(mode)

    /** A strategy with its version, as "id@1.0.0". */
    fun strategy(id: String): String = "$id@${read("strategies/$id.json").getValue("version").jsonPrimitive.content}"

    private fun read(path: String): JsonObject {
        val stream = requireNotNull(TeachingLibrary::class.java.getResourceAsStream("/$path")) { "no $path" }
        return Json.parseToJsonElement(stream.bufferedReader().use { it.readText() }).jsonObject
    }
}
