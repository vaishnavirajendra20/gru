package com.gru.app.core.learning

import com.gru.app.core.model.Evidence
import com.gru.app.core.model.EvidenceSource
import com.gru.app.core.model.Level
import com.gru.app.core.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

private const val DAY = 86_400_000L
private const val STUDENTS = 200
private const val STEPS = 12

private fun seen(
    day: Int,
    source: EvidenceSource = EvidenceSource.READ,
    share: Float? = null,
    helped: Boolean = false,
    type: QuestionType? = QuestionType.SHORT,
    level: Level? = Level.RECALL,
) = Evidence("c", source, "$source$day$share$helped$type", day * DAY, questionType = type, level = level, helped = helped, share = share)

private fun answer(
    day: Int,
    share: Float,
    helped: Boolean = false,
    type: QuestionType = QuestionType.SHORT,
    level: Level = Level.RECALL,
) = seen(day, EvidenceSource.TEST, share, helped, type, level)

class MasteryTest {
    private fun state(
        vararg evidence: Evidence,
        day: Int = 10,
    ) = mastery(evidence.toList(), day * DAY).state

    @Test
    fun `each state needs what the specification says`() {
        assertEquals(MasteryState.NOT_ENCOUNTERED, state())
        assertEquals(MasteryState.ENCOUNTERED, state(seen(1)))
        assertEquals(MasteryState.STUDIED, state(seen(1), seen(2, EvidenceSource.ASKED)))
        assertEquals(MasteryState.PRACTISED_WITH_HELP, state(answer(1, 1f, helped = true)))
        assertEquals(MasteryState.DEMONSTRATED, state(answer(1, 1f)))
        val two = arrayOf(answer(1, 1f), answer(2, 1f, type = QuestionType.PROBLEM, level = Level.APPLICATION))
        assertEquals(MasteryState.DEMONSTRATED_NEW_CONTEXT, state(*two))
        assertEquals(MasteryState.NEEDS_REVISION, state(*two, answer(3, 0f)))
        assertEquals(MasteryState.NEEDS_REVISION, state(answer(1, 1f), day = 40))
        assertEquals(MasteryState.DEMONSTRATED_NEW_CONTEXT, state(*two, day = 40))
    }

    @Test
    fun `one right pick, a self-marked card or unsure marking does not show mastery`() {
        val pick = answer(1, 1f, type = QuestionType.MCQ)
        assertEquals(MasteryState.PRACTISED_WITH_HELP, state(pick))
        assertEquals(MasteryState.DEMONSTRATED, state(pick, answer(2, 1f, type = QuestionType.TRUE_FALSE)))
        assertEquals(MasteryState.PRACTISED_WITH_HELP, state(seen(1, EvidenceSource.CARD, share = 1f)))
        assertEquals(MasteryState.PRACTISED_WITH_HELP, state(answer(1, 1f).copy(confidence = 0.4f)))
        assertEquals(MasteryState.NOT_ENCOUNTERED, state(answer(1, 1f).copy(removed = true)))
    }

    /** Simulated students of four habits: the rules must never credit what a habit cannot show. */
    private fun student(
        habit: String,
        random: Random,
    ): List<Evidence> =
        (1..STEPS).map { day ->
            val type = QuestionType.entries.random(random)
            val level = Level.entries.random(random)
            when (habit) {
                "reader" -> seen(day, if (random.nextBoolean()) EvidenceSource.READ else EvidenceSource.ASKED)
                "helped" -> answer(day, random.nextFloat(), helped = true, type = type, level = level)
                "weak" -> answer(day, random.nextFloat() / 3, type = type, level = level)
                else -> answer(day, if (random.nextFloat() < 0.9f) 1f else 0.3f, type = type, level = level)
            }
        }

    @Test
    fun `simulated students are not over-credited`() {
        val random = Random(7)
        val reached =
            listOf("reader", "helped", "weak", "strong").associateWith { habit ->
                (1..STUDENTS).map { mastery(student(habit, random), (STEPS + 1) * DAY).state }
            }
        assertTrue(reached.getValue("reader").all { it <= MasteryState.STUDIED })
        assertTrue(reached.getValue("helped").all { it <= MasteryState.PRACTISED_WITH_HELP })
        assertTrue(reached.getValue("weak").all { it <= MasteryState.STUDIED })
        val strong = reached.getValue("strong")
        assertTrue(strong.count { it >= MasteryState.DEMONSTRATED } > STUDENTS * 9 / 10)
    }

    /** How far the states move when the numbers in the rules are changed; written out to be read. */
    @Test
    fun `sensitivity of the rules`() {
        val random = Random(11)
        // A few answers of mixed quality, then a gap: the cases where the numbers can matter.
        val students =
            (1..STUDENTS).map {
                (1..random.nextInt(1, 4)).map { day ->
                    val share = listOf(0f, 0.75f, 0.9f, 1f).random(random)
                    answer(day, share, type = QuestionType.entries.random(random), level = Level.entries.random(random))
                } to random.nextLong(4, 120) * DAY
            }
        val base = students.map { (evidence, now) -> mastery(evidence, now).state }
        val changes =
            mapOf(
                "right=0.7" to MasteryRules(right = 0.7f),
                "right=0.95" to MasteryRules(right = 0.95f),
                "picks=1" to MasteryRules(picks = 1),
                "picks=3" to MasteryRules(picks = 3),
                "stale=14" to MasteryRules(staleDays = 14, staleDaysNewContext = 28),
                "stale=90" to MasteryRules(staleDays = 90, staleDaysNewContext = 180),
            ).map { (name, rules) ->
                val changed = students.map { (evidence, now) -> mastery(evidence, now, rules).state }
                val moved = changed.zip(base).count { (a, b) -> a != b }
                "$name: $moved of $STUDENTS changed state"
            }
        File("build").mkdirs()
        File("build/mastery-sensitivity.txt").writeText(changes.joinToString("\n", postfix = "\n"))
    }
}
