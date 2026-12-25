package com.gru.app.core.teaching

import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectTest {
    @Test
    fun problemsAreTakenForTheirSubject() {
        val wanted =
            mapOf(
                "Solve 2x + 6 = 14" to Subject.MATHS,
                "A car accelerates from 5 m/s to 25 m/s in 4 s. Find the acceleration." to Subject.PHYSICS,
                "How many moles of water form from 4 g of H2?" to Subject.CHEMISTRY,
                "Balance H2 + O2 -> H2O" to Subject.CHEMISTRY,
                "Find the area of a circle of radius 3" to Subject.MATHS,
            )
        wanted.forEach { (problem, subject) -> assertEquals(problem, subject, Subject.of(problem)) }
    }

    @Test
    fun aPhysicsProblemStartsItsOwnWay() {
        val decision =
            PolicyEngine.decide(TaskType.PROBLEM_SOLVING, TeachingMode.LEARN_WITH_ME, "A ball is thrown at 5 m/s. Find the height.")
        assertEquals("physics-problem-stages@1.0.0", decision.strategyId)
    }
}
