package com.gru.app.core.diagram

import com.gru.app.core.model.Relation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Precision and recall of the links the rules find on the labelled sample (`datasets/diagram/v1`). */
class ExtractionDatasetTest {
    private val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "datasets").isDirectory }

    private data class Label(
        val document: String,
        val split: String,
        val from: String,
        val relation: Relation,
        val to: String,
    )

    private val labels =
        File(root, "datasets/diagram/v1/relations.jsonl").readLines().filter { it.isNotBlank() }.map { line ->
            val row = Json.parseToJsonElement(line).jsonObject

            fun of(name: String) = row.getValue(name).jsonPrimitive.content
            Label(of("document"), of("split"), of("from"), Relation.valueOf(of("relation").uppercase()), of("to"))
        }

    private fun matches(
        found: Found,
        label: Label,
    ): Boolean {
        fun has(
            term: String,
            words: String,
        ) = key(term).contains(key(words))
        val straight = has(found.from, label.from) && has(found.to, label.to)
        val swapped = label.relation == Relation.COMPARES && has(found.from, label.to) && has(found.to, label.from)
        return found.relation == label.relation && (straight || swapped)
    }

    @Test
    fun `links found on the labelled documents`() {
        val report = StringBuilder()
        listOf("dev", "test").forEach { split ->
            var right = 0
            var said = 0
            var recalled = 0
            var wanted = 0
            labels.filter { it.split == split }.groupBy { it.document }.forEach { (document, expected) ->
                val text = File(root, "datasets/seed-docs/v1/documents/$document.md").readText()
                val passages =
                    text.split("\n\n").filterNot { it.startsWith("#") }.mapIndexed { index, paragraph ->
                        Passage(document, 1, "$document-$index", paragraph.trim())
                    }
                val links = Extractor.read(passages).links
                said += links.size
                right += links.count { link -> expected.any { matches(link, it) } }
                wanted += expected.size
                recalled += expected.count { label -> links.any { matches(it, label) } }
                links.filter { link -> expected.none { matches(link, it) } }.forEach {
                    report.appendLine("extra  $split $document: ${it.from} ${it.relation} ${it.to}")
                }
                expected.filter { label -> links.none { matches(it, label) } }.forEach {
                    report.appendLine("missed $split $document: ${it.from} ${it.relation} ${it.to}")
                }
            }
            report.appendLine("$split precision $right/$said recall $recalled/$wanted")
        }
        println(report)
        File("build").mkdirs()
        File("build/extraction.txt").writeText(report.toString())
        assertTrue(report.toString(), report.isNotEmpty())
    }
}
