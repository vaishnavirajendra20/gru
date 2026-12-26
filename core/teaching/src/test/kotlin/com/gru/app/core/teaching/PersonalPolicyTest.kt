package com.gru.app.core.teaching

import com.gru.app.core.model.Depth
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonalPolicyTest {
    /** What the learning record changes (T10.9) is wording and approach; never how much of an answer is given away. */
    @Test
    fun `level and a repeated mistake never change what may be revealed`() {
        for (task in TaskType.entries) {
            for (mode in TeachingMode.entries) {
                for (given in 0..MOST_GIVEN) {
                    val plain = PolicyEngine.decide(task, mode, "Why is it so?", Signals(hintLevel = given))
                    Depth.entries.forEach { level ->
                        val personal = Signals(hintLevel = given, level = level, repeatedError = true)
                        val made = PolicyEngine.decide(task, mode, "Why is it so?", personal)
                        assertEquals(plain.hintLevel, made.hintLevel)
                        assertEquals(plain.mayReveal, made.mayReveal)
                    }
                }
            }
        }
    }

    private companion object {
        const val MOST_GIVEN = 5
    }
}
