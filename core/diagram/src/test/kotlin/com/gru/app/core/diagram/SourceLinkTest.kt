package com.gru.app.core.diagram

import com.gru.app.core.model.DiagramType
import com.gru.app.core.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Plan T9.5.3 and T9.10.1 over the six seed documents: every link said to be from a file carries a sentence that is in
 * that file, and the audit finds no link its sentence does not bear out.
 */
class SourceLinkTest {
    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private fun flat(text: String) = text.replace(Regex("\\s+"), " ").trim()

    @Test
    fun `every link from a file points at a sentence in it`() {
        var diagrams = 0
        var links = 0
        var inFile = 0
        var causes = 0
        val unsupported = mutableListOf<String>()
        File(root, "datasets/seed-docs/v1/documents").listFiles()!!.sortedBy { it.name }.forEach { file ->
            val passages =
                file.readText().split("\n\n").filterNot { it.startsWith("#") }.mapIndexed { index, paragraph ->
                    Passage(file.nameWithoutExtension, 1, "${file.nameWithoutExtension}-$index", paragraph.trim())
                }
            val extraction = Extractor.read(passages)
            val whole = flat(file.readText())
            DiagramType.entries.filter { it != DiagramType.COMPARISON }.forEach { type ->
                val diagram = Builders.build(type, file.name, passages, extraction)?.diagram ?: return@forEach
                diagrams++
                diagram.edges.filter { it.origin == Origin.SOURCE && it.sources.isNotEmpty() }.forEach { edge ->
                    links++
                    if (edge.sources.all { flat(it.quote) in whole }) inFile++
                    if (edge.relation.name == "CAUSES") causes++
                }
                audit(diagram).forEach { unsupported.add("${file.name} $type ${it.reason}") }
            }
        }
        val report =
            "diagrams $diagrams; links with a sentence $links, found in the file $inFile; " +
                "causes $causes; unsupported $unsupported"
        File("build").mkdirs()
        File("build/source-links.txt").writeText(report + "\n")
        assertEquals(report, links, inFile)
        assertEquals(report, emptyList<String>(), unsupported)
    }
}
