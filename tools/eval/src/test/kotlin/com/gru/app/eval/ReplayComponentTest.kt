package com.gru.app.eval

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplayComponentTest {
    private fun json(text: String) = Dataset.json.parseToJsonElement(text) as JsonObject

    private val score = checkNotNull(Scorers.forTask("retrieval"))

    @Test
    fun aHalfAnswerIsCorrectlyCitedButNotCovered() {
        val scores =
            score(
                json("""{"mustAbstain":false,"expectedPassageIds":["a","b"]}"""),
                json("""{"ranked":["a","b"],"answered":true,"abstained":false,"cited":["b"],"grounded":true}"""),
            )
        assertEquals(1.0, scores.getValue("citation_correctness"), 0.0)
        assertEquals(0.5, scores.getValue("citation_coverage"), 0.0)
    }

    @Test
    fun retrievalAloneSaysNothingAboutAnswering() {
        val scores = score(json("""{"mustAbstain":true,"expectedPassageIds":[]}"""), json("""{"ranked":["a"]}"""))
        assertEquals(emptyMap<String, Double>(), scores)
    }

    @Test
    fun anAnswerToWhatTheFilesDoNotHoldIsCounted() {
        val scores =
            score(
                json("""{"mustAbstain":true,"expectedPassageIds":[]}"""),
                json("""{"ranked":[],"answered":true,"abstained":false,"cited":[],"grounded":false}"""),
            )
        assertEquals(0.0, scores.getValue("unanswerable_refused"), 0.0)
    }
}
