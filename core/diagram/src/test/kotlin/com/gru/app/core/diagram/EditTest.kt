package com.gru.app.core.diagram

import com.gru.app.core.model.Diagram
import com.gru.app.core.model.DiagramEdge
import com.gru.app.core.model.DiagramNode
import com.gru.app.core.model.DiagramSource
import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.Origin
import com.gru.app.core.model.Relation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditTest {
    private val source = DiagramSource("d", 1, "c", "A is part of B.")

    private fun chain(type: DiagramType) =
        Diagram(
            "x",
            type,
            "T",
            listOf(DiagramNode("n1", "A", sources = listOf(source)), DiagramNode("n2", "B"), DiagramNode("n3", "C")),
            listOf(
                DiagramEdge("e1", "n1", "n2", Relation.PART_OF, sources = listOf(source)),
                DiagramEdge("e2", "n2", "n3", Relation.PART_OF, sources = listOf(source)),
            ),
        )

    @Test
    fun `what the student writes is theirs and claims no sentence`() {
        val renamed = Edits.rename(chain(DiagramType.CONCEPT_MAP), "n1", " Proton ")!!
        assertEquals("Proton" to Origin.STUDENT, renamed.nodes[0].let { it.label to it.origin })
        assertEquals(emptyList<DiagramSource>(), renamed.nodes[0].sources)
        val relinked = Edits.relink(renamed, "e1", Relation.CAUSES, "makes")!!
        assertEquals(Origin.STUDENT, relinked.edges[0].origin)
        assertEquals(emptyList<DiagramSource>(), relinked.edges[0].sources)
    }

    @Test
    fun `a change that makes no sense is not made`() {
        val map = chain(DiagramType.CONCEPT_MAP)
        assertNull(Edits.connect(map, "n3", "n1", Relation.PART_OF))
        assertNull(Edits.connect(map, "n1", "n1", Relation.RELATED))
        assertNull(Edits.connect(map, "n1", "n2", Relation.RELATED))
        assertNull(Edits.rename(map, "n1", "  "))
    }

    @Test
    fun `removing from a mind map takes the branch and from a process joins the ends`() {
        val map = Edits.remove(chain(DiagramType.MIND_MAP), "n2")!!
        assertEquals(listOf("n1"), map.nodes.map { it.id })
        val process = Edits.remove(chain(DiagramType.FLOWCHART), "n2")!!
        assertEquals(listOf("n1" to "n3"), process.edges.map { it.from to it.to })
    }

    @Test
    fun `changes can be taken back and done again`() {
        val history = History()
        val first = chain(DiagramType.CONCEPT_MAP)
        val second = Edits.add(first, "n3", "D", null)!!
        history.changed(first)
        assertEquals(first, history.undo(second))
        assertEquals(second, history.redo(first))
        assertEquals(false, history.canRedo)
    }
}
