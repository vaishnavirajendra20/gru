package com.gru.app.core.assessment

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenariosTest {
    @Test
    fun aClassmatesMistakeIsLabelledAsGoingBeyondTheFileAndAsksOnlyForWhatItSays() =
        runTest {
            val sentence = "The resistance of a metal increases when its temperature rises."
            val question = Classmate().make(slot(sentence))!!
            assertTrue(question.extension)
            assertTrue("decreases" in question.text)
            assertEquals(
                sentence,
                question.rubric.points
                    .last()
                    .text,
            )
            assertEquals(sentence, question.sources.single().quote)
            assertNull(Classmate().make(slot("Mass is a measure of the inertia of a body.")))
        }
}
