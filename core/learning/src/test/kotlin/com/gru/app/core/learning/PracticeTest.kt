package com.gru.app.core.learning

import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.Level
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.Origin
import com.gru.app.core.model.StudyConcept
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

private const val DAY = 86_400_000L
private const val TOPICS = 12
private const val WEAK = 4
private const val LEARNERS = 200

class PracticeTest {
    private val names = listOf("force", "mole", "atom", "energy", "velocity")
    private val concepts = names.map { StudyConcept(it, it) }

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun recommend(case: JsonObject): List<String> {
        val now = case.getValue("nowDay").jsonPrimitive.long * DAY
        val evidence =
            case.getValue("evidence").jsonArray.map { it.jsonObject }.mapIndexed { i, row ->
                Evidence(
                    row.text("concept"),
                    EvidenceSource.valueOf(row.text("source")),
                    "$i",
                    row.getValue("day").jsonPrimitive.long * DAY,
                    share = row["share"]?.jsonPrimitive?.float,
                    helped = row["helped"]?.jsonPrimitive?.content == "true",
                    mistakes = if (row["share"]?.jsonPrimitive?.float == 0f) WRONG else emptySet(),
                )
            }
        val needs =
            case.getValue("needs").jsonArray.map { pair ->
                val (from, to) = pair.jsonArray.map { it.jsonPrimitive.content }
                ConceptLink(from, to, LinkKind.PREREQUISITE, Origin.SOURCE, 1f)
            }
        val goals =
            case.getValue("goals").jsonArray.map { it.jsonObject }.map {
                LearningGoal("g", it.text("title"), it.getValue("examDay").jsonPrimitive.long * DAY, 0, 0)
            }
        return Recommender
            .recommend(
                Profile.topics(concepts, evidence, now),
                mistakeHistory(concepts, evidence),
                ConceptGraph(needs),
                goals,
                now,
            ).map { it.topic.concept.id }
    }

    @Test
    fun `the recommendation set is met`() {
        val cases =
            File("../../datasets/recommendation/v1/cases.jsonl").readLines().map { Json.parseToJsonElement(it).jsonObject }
        val failed =
            cases.filter { case ->
                val got = recommend(case)
                val first =
                    case
                        .getValue("first")
                        .takeIf { it != JsonNull }
                        ?.jsonPrimitive
                        ?.content
                val never = case.getValue("never").jsonArray.map { it.jsonPrimitive.content }
                got.firstOrNull() != first || got.any { it in never }
            }
        assertEquals(emptyList<String>(), failed.map { it.text("id") + " " + recommend(it) })
    }

    /** Learners with a few weak topics; how many of the three topics chosen are truly weak, against picking at random. */
    @Test
    fun `adaptive choice finds weak topics more often than chance`() {
        val random = Random(5)
        val topics = (1..TOPICS).map { StudyConcept("t$it", "t$it") }
        val sources = topics.map { ConceptSource(it.id, "doc-${it.id}", 1, "${it.id} is a thing.", true) }
        var found = 0
        var chosen = 0
        repeat(LEARNERS) {
            val weak =
                topics
                    .shuffled(random)
                    .take(WEAK)
                    .map { it.id }
                    .toSet()
            val evidence =
                topics.flatMap { topic ->
                    val chance = if (topic.id in weak) 0.3f else 0.85f
                    (1..2).map { day ->
                        val share = if (random.nextFloat() < chance) 1f else 0f
                        Evidence(topic.id, EvidenceSource.TEST, "${topic.id}-$day", day * DAY, share = share)
                    }
                }
            val now = 5 * DAY
            val recommendations =
                Recommender.recommend(Profile.topics(topics, evidence, now), emptyList(), ConceptGraph(emptyList()), emptyList(), now)
            val plan = Practice.plan(recommendations, sources, now) ?: return@repeat
            chosen += plan.topics.size
            found += plan.topics.count { it.topic.concept.id in weak }
        }
        val share = found.toFloat() / chosen
        File("build").mkdirs()
        File("build/adaptive-selection.txt").writeText(
            "weak topics among those chosen: $found of $chosen (${"%.2f".format(
                share,
            )}); picking at random: ${"%.2f".format(WEAK.toFloat() / TOPICS)}\n",
        )
        assertTrue(share > 2 * WEAK.toFloat() / TOPICS)
    }

    @Test
    fun `levels follow how far the topic has got`() {
        val read = Evidence("force", EvidenceSource.ASKED, "q", DAY)
        val topics = Profile.topics(concepts, listOf(read), 2 * DAY)
        val recommendations = Recommender.recommend(topics, emptyList(), ConceptGraph(emptyList()), emptyList(), 2 * DAY)
        val plan = Practice.plan(recommendations, listOf(ConceptSource("force", "d", 1, "Force is a push.", true)), 2 * DAY)
        assertEquals(Level.UNDERSTANDING, plan!!.config.to)
        assertEquals(listOf("force"), plan.config.focus)
    }

    private companion object {
        val WRONG = setOf(com.gru.app.core.model.MistakeKind.WRONG_CLAIM)
    }
}
