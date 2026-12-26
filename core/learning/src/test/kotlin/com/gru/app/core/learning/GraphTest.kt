package com.gru.app.core.learning

import com.gru.app.core.diagram.Extractor
import com.gru.app.core.diagram.Passage
import com.gru.app.core.model.ConceptLink
import com.gru.app.core.model.ConceptSource
import com.gru.app.core.model.LinkKind
import com.gru.app.core.model.Origin
import com.gru.app.core.model.StudyConcept
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphTest {
    private fun need(
        from: String,
        to: String,
        removed: Boolean = false,
    ) = ConceptLink(from, to, LinkKind.PREREQUISITE, Origin.SOURCE, 1f, removed = removed)

    @Test
    fun `what is needed comes first, gaps are named and loops are refused`() {
        val graph = ConceptGraph(listOf(need("mass", "force"), need("force", "work"), need("work", "mass", removed = true)))
        assertEquals(listOf("mass", "force", "work"), graph.learningOrder(listOf("work", "force", "mass")))
        assertEquals(listOf("force"), graph.gaps("work", mapOf("force" to MasteryState.STUDIED)))
        assertTrue(graph.gaps("work", mapOf("force" to MasteryState.DEMONSTRATED)).isEmpty())
        assertTrue(graph.wouldLoop("work", "mass"))
    }

    @Test
    fun `a guess comes from a definition that uses another defined topic, and is marked as a guess`() {
        val concepts = listOf(StudyConcept("momentum", "Momentum"), StudyConcept("velocity", "Velocity"))
        val sources =
            listOf(
                ConceptSource("velocity", "d", 1, "Velocity is the rate of change of position.", true),
                ConceptSource("momentum", "d", 1, "Momentum is mass times velocity.", true),
            )
        val guess = guessedPrerequisites(concepts, sources, emptyList()).single()
        assertEquals("velocity" to "momentum", guess.from to guess.to)
        assertEquals(Origin.AI_INFERENCE, guess.origin)
        assertTrue(guessedPrerequisites(concepts, sources, listOf(need("momentum", "velocity"))).isEmpty())
    }

    @Test
    fun `a stated dependence becomes a need`() {
        val text = "Kinetic energy depends on speed."
        val gathered = Concepts.gather(Extractor.read(listOf(Passage("d", 1, "c", text))))
        val link = gathered.links.single { it.kind == LinkKind.PREREQUISITE }
        assertEquals("speed" to "kinetic energy", link.from to link.to)
    }
}
