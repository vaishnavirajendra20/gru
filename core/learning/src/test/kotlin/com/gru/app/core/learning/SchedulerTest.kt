package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.LearningGoal
import com.gru.app.core.model.RevisionItem
import com.gru.app.core.model.RevisionKind
import com.gru.app.core.model.RevisionStatus
import com.gru.app.core.model.StudyConcept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private const val DAY = 86_400_000L

class SchedulerTest {
    private val card = RevisionItem("i", "c", RevisionKind.CONCEPT, "f", "b", due = 0)

    @Test
    fun `gaps grow on success, start again on failure and stay inside the time to an exam`() {
        var item = card
        val gaps =
            (1..4).map {
                item = reviewed(item, Grade.GOOD, 0)
                item.intervalDays
            }
        assertEquals(listOf(1, 3, 8, 20), gaps)
        val failed = reviewed(item, Grade.AGAIN, 0)
        assertEquals(1 to 0, failed.intervalDays to failed.streak)
        assertEquals(1, failed.lapses)
        assertEquals(24, reviewed(item, Grade.HARD, 0).intervalDays)
        assertEquals(5, reviewed(item, Grade.GOOD, 0, daysToExam = 10).intervalDays)
        assertEquals(1, reviewed(item, Grade.GOOD, 0, daysToExam = 1).intervalDays)
    }

    @Test
    fun `no run of answers ever gives a gap under a day or over half a year`() {
        val random = Random(3)
        var item = card
        repeat(2_000) {
            item = reviewed(item, Grade.entries.random(random), 0)
            assertTrue(item.intervalDays in 1..180)
        }
    }

    @Test
    fun `a session takes due active items for the time there is`() {
        val items =
            (1..6).map { card.copy(id = "$it", due = it * DAY) } + card.copy(id = "x", status = RevisionStatus.DISMISSED)
        assertEquals(listOf("1", "2"), Cards.session(items, emptyList(), 5 * DAY, 4).map { it.id })
        assertEquals(5, Cards.session(items, emptyList(), 5 * DAY, 60).size)
        assertEquals(3 * DAY + 0, postponed(card, 3, 0).due)
        assertEquals(3, perDay(20, 7))
    }

    @Test
    fun `recommendations say why, and an exam raises the topic it names`() {
        val concepts = listOf(StudyConcept("force", "Force"), StudyConcept("mole", "Mole"), StudyConcept("atom", "Atom"))

        fun answer(
            id: String,
            share: Float,
        ) = Evidence(id, EvidenceSource.TEST, "$id$share", DAY, share = share)
        val read = Evidence("atom", EvidenceSource.READ, "d", DAY)
        val topics = Profile.topics(concepts, listOf(answer("force", 0.2f), answer("mole", 0.6f), read), 2 * DAY)
        val graph = ConceptGraph(emptyList())
        val plain = Recommender.recommend(topics, emptyList(), graph, emptyList(), 2 * DAY)
        assertEquals(listOf("force", "mole"), plain.map { it.topic.concept.id })
        assertTrue(Reason.NOT_YET_SHOWN in plain.first().reasons)
        val goal = LearningGoal("g", "Exam on the mole", 10 * DAY, 0, 0)
        val named = Recommender.recommend(topics, emptyList(), graph, listOf(goal), 2 * DAY)
        assertEquals(
            "mole",
            named
                .first()
                .topic.concept.id,
        )
        assertTrue(Reason.EXAM in named.first().reasons)
    }
}
