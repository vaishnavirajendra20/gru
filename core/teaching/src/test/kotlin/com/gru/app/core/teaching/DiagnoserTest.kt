package com.gru.app.core.teaching

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.model.DocumentChunk
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.SearchHit
import com.gru.app.core.reliability.PromptRunner
import com.gru.app.core.reliability.StructuredGenerator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val FILE = "All objects fall with the same acceleration when air resistance is ignored."
private const val SAID = "I think heavier objects fall faster"

class DiagnoserTest {
    private suspend fun diagnose(reply: String): Diagnosis {
        val provider = FakeLanguageModelProvider()
        provider.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = 2048))
        provider.reply = { listOf(reply) }
        val hit = SearchHit("Motion", DocumentChunk("d", 1, 0, null, FILE), "", 1.0)
        return Diagnoser(StructuredGenerator(PromptRunner(provider))).diagnose(SAID, listOf(hit))
    }

    private fun reply(
        location: String,
        evidence: String,
        confidence: Double,
    ) = """{"correct":false,"type":"false_assumption","location":"$location","evidence":"$evidence",""" +
        """"question":"What if you drop two balls?","confidence":$confidence}"""

    @Test
    fun aMistakeIsStatedOnlyWhenBothQuotesAreRealAndTheModelIsSure() =
        runTest {
            assertTrue(diagnose(reply("heavier objects fall faster", FILE, 0.9)) is Diagnosis.Found)
            assertTrue(diagnose(reply("heavier objects fall faster", FILE, 0.4)) is Diagnosis.Unsure)
            assertTrue(diagnose(reply("light things float", FILE, 0.9)) is Diagnosis.Unsure)
            assertTrue(diagnose(reply("heavier objects fall faster", "Mass matters.", 0.9)) is Diagnosis.Unsure)
        }

    @Test
    fun aStatementThatAgreesIsLeftToTheAnswer() =
        runTest {
            assertEquals(Diagnosis.NothingWrong, diagnose("""{"correct":true}"""))
        }
}
