package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.StudyConcept
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant

private val PRETTY = Json { prettyPrint = true }

private fun time(at: Long) = Instant.ofEpochMilli(at).toString()

/** The learning record as readable text the student can keep or show (T10.10.3). What was removed stays out. */
fun learningExport(
    goals: List<LearningGoal>,
    concepts: List<StudyConcept>,
    evidence: List<Evidence>,
    items: List<RevisionItem>,
): String {
    val names = concepts.associate { it.id to it.name }
    val data =
        buildJsonObject {
            putJsonArray("goals") {
                goals.forEach { goal ->
                    addJsonObject {
                        put("title", goal.title)
                        goal.examDate?.let { put("exam", time(it)) }
                    }
                }
            }
            putJsonArray("seen") {
                evidence.filterNot { it.removed }.sortedBy { it.at }.forEach { row ->
                    addJsonObject {
                        put("topic", names[row.conceptId] ?: row.conceptId)
                        put("from", row.source.name)
                        put("at", time(row.at))
                        row.share?.let { put("right", it) }
                        if (row.helped) put("helped", true)
                    }
                }
            }
            putJsonArray("cards") {
                items.forEach { item ->
                    addJsonObject {
                        put("question", item.front)
                        put("answer", item.back)
                        put("due", time(item.due))
                    }
                }
            }
        }
    return PRETTY.encodeToString(
        kotlinx.serialization.json.JsonObject
            .serializer(),
        data,
    )
}
