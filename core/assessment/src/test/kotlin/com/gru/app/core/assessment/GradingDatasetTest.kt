package com.gru.app.core.assessment

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The marking with no model on `datasets/grading`; the figures are written to the build folder. */
class GradingDatasetTest {
    @Test
    fun marksTheDataset() =
        runTest {
            val grader = Grader()
            val lines =
                gradingCases().map {
                    val marked = grader.grade(it.question, it.answer)
                    "${it.id}\t${it.kind}\t${it.expected}\t${marked.marks}\t${marked.outOf}\t${marked.needsReview}"
                }
            File("build/grading-rules.tsv").writeText(lines.joinToString("\n"))
            assertTrue(lines.size >= 50)
        }
}
