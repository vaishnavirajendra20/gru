package com.gru.app.core.ingestion

import com.gru.app.core.model.DocumentPage

private const val MIN_PAGES = 3
private const val SHARE = 0.6
private const val EDGE_LINES = 1

private val LIGATURES =
    mapOf('\uFB00' to "ff", '\uFB01' to "fi", '\uFB02' to "fl", '\uFB03' to "ffi", '\uFB04' to "ffl", '\uFB05' to "st", '\uFB06' to "st")
private val BROKEN_WORD = Regex("""(\p{L})[-\u00AD]\r?\n\s*(\p{Ll})""")
private val DIGITS = Regex("""\d+""")

/** Repairs what printing does to text (plan T3.2.2). */
object TextCleanup {
    /** Writes ligatures out and joins words split at the end of a line. */
    fun repair(text: String): String {
        val plain = if (text.any { it in LIGATURES }) text.map { LIGATURES[it] ?: it.toString() }.joinToString("") else text
        return plain.replace(BROKEN_WORD, "$1$2").replace("\u00AD", "")
    }

    /**
     * Drops running headers, footers and page numbers: lines at the top or bottom of most pages that differ at most in
     * their digits. The stored page text keeps them; only searching and answering leave them out.
     */
    fun withoutRunningLines(pages: List<DocumentPage>): List<DocumentPage> {
        if (pages.size < MIN_PAGES) return pages
        val lines = pages.map { page -> page.text.lines().filter(String::isNotBlank) }
        val counts = lines.flatMap { edges(it).map { i -> key(it[i]) }.toSet() }.groupingBy { it }.eachCount()
        val running = counts.filterValues { it >= MIN_PAGES && it >= pages.size * SHARE }.keys
        if (running.isEmpty()) return pages
        return pages.mapIndexed { n, page ->
            val own = lines[n]
            val drop = edges(own).filter { key(own[it]) in running }.toSet()
            page.copy(text = own.filterIndexed { i, _ -> i !in drop }.joinToString("\n"))
        }
    }

    private fun edges(lines: List<String>): Set<Int> = lines.indices.filter { it < EDGE_LINES || it >= lines.size - EDGE_LINES }.toSet()

    private fun key(line: String) = line.trim().replace(DIGITS, "#").lowercase()
}
