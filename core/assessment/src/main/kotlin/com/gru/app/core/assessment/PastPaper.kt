package com.gru.app.core.assessment

import com.gru.app.core.model.Difficulty
import com.gru.app.core.model.Level
import com.gru.app.core.model.Question
import com.gru.app.core.model.QuestionSource
import com.gru.app.core.model.QuestionType
import com.gru.app.core.model.Rubric
import com.gru.app.core.model.RubricPoint

// "1.", "1)", "Q1." or "Question 1:"; a colon only after the word, so that the "2:" of a ratio is not a question.
private val QUESTION =
    Regex("""(?i)^\s*(?:Question\s+|Q\.?\s*)?(\d{1,2})(?:[.)]|(?<=Question \d):|(?<=Question \d\d):)\s+(.*)$""")

/** A part numbered "(i)", whose marks add to those of the other parts. */
private val ROMAN_PART = Regex("""(?i)^\s*\(?(i{1,3}|iv|vi{0,3})\)\s.*""")
private val OPTION = Regex("""^\s*\(?([a-dA-D])\)\s+(.*)$""")

// "[2]", "(2 marks)" or a "(2)" set apart from the words; the "(2)" of "f(2)" is not marks.
private val MARKS =
    Regex(
        """(?:\[\s*(\d{1,2})\s*(?:marks?)?\s*]|""" +
            """\(\s*(\d{1,2})\s*marks?\s*\)|""" +
            """(?<=\s)\(\s*(\d{1,2})\s*\))\s*$""",
        RegexOption.IGNORE_CASE,
    )

/** What a part of a question begins with, which a choice of answers does not. */
private val COMMAND =
    Regex(
        """(?i)^(find|calculate|explain|state|describe|show|determine|work out|solve|""" +
            """write|give|draw|prove|derive|name|define|why|how|what)\b.*""",
    )
private val MINUTES = Regex("""(?i)\btime\b[^\n\d]*(\d{1,3})\s*(min|hour|hr)""")

// Headings and printer's notes, which are no part of any question.
private val SECTION =
    Regex("""(?i)^\s*((section|part)\s+[A-Z0-9]\b.*|\[?\s*turn over\s*]?|end of (the )?(paper|questions?)|blank page)\s*$""")
private val ANSWER_LETTER = Regex("""^\s*\(?([a-dA-D])\)?(?:\s|$)""")
private val ACCEPT = Regex("""(?i)^\s*(accept|allow)\s*:\s*(.*)$""")
private val REJECT = Regex("""(?i)^\s*(reject|do not accept|common error)\s*:\s*(.*)$""")

private const val MINUTES_PER_HOUR = 60
private const val LONG_MARKS = 4

/** One numbered question as read: its lines, its options and its marks. */
private class Item(
    val number: Int,
    val text: StringBuilder = StringBuilder(),
    val options: MutableList<String> = mutableListOf(),
    var marks: Int? = null,
    /** The marks of lettered lines, which make them parts of the question and not choices. */
    var partMarks: Int = 0,
)

private fun marksAtEnd(line: String): Pair<String, Int?> {
    val found = MARKS.find(line) ?: return line.trim() to null
    return line.substring(0, found.range.first).trim() to
        found.groupValues
            .drop(1)
            .first(String::isNotEmpty)
            .toInt()
}

private fun items(text: String): List<Item> {
    val all = mutableListOf<Item>()
    text.lineSequence().filterNot { it.isBlank() || SECTION.matches(it) }.forEach { line ->
        val (words, marks) = marksAtEnd(line)
        val starts = QUESTION.find(words)
        val option = OPTION.find(words)
        // Numbers must rise by one, so that "2. " inside an answer is not taken for a new question.
        val next = (all.lastOrNull()?.number ?: 0) + 1
        val item =
            if (starts != null && starts.groupValues[1].toInt() == next) {
                Item(next, StringBuilder(starts.groupValues[2])).also(all::add)
            } else {
                all.lastOrNull()?.also {
                    if (option != null) it.options += option.groupValues[2] else it.text.append('\n').append(words)
                }
            }
        if ((option != null || ROMAN_PART.matches(words)) && marks != null) {
            item?.apply { partMarks += marks }
        } else if (marks != null) {
            item?.marks = marks
        }
    }
    all.forEach(::joinParts)
    return all
}

/** Lettered lines that carry marks, or all ask for something, are parts: they stay in the question. */
private fun joinParts(item: Item) {
    val parts = item.partMarks > 0 || (item.options.isNotEmpty() && item.options.all(COMMAND::matches))
    if (!parts) return
    item.options.forEachIndexed { at, part ->
        item.text
            .append("\n(")
            .append('a' + at)
            .append(") ")
            .append(part)
    }
    item.options.clear()
    if (item.partMarks > 0) item.marks = item.partMarks
}

/** The time a paper gives, in minutes, when it says one. */
fun paperMinutes(paper: String): Int? {
    val found = MINUTES.find(paper) ?: return null
    val number = found.groupValues[1].toInt()
    return if (found.groupValues[2].lowercase() == "min") number else number * MINUTES_PER_HOUR
}

/** What a mark scheme says for one question. */
private data class SchemeEntry(
    val points: List<RubricPoint>,
    val accept: List<String>,
    val reject: List<String>,
)

private fun entry(item: Item): SchemeEntry {
    val accept = mutableListOf<String>()
    val reject = mutableListOf<String>()
    val points = mutableListOf<RubricPoint>()
    item.text.lineSequence().filter(String::isNotBlank).forEach { line ->
        val allowed = ACCEPT.find(line)
        val refused = REJECT.find(line)
        when {
            allowed != null -> {
                accept += allowed.groupValues[2]
            }

            refused != null -> {
                reject += refused.groupValues[2]
            }

            else -> {
                val (words, marks) = marksAtEnd(line)
                points += RubricPoint(words, marks ?: 1)
            }
        }
    }
    return SchemeEntry(points, accept, reject)
}

/** The scheme's lines keep their own marks, which [items] would otherwise take as the question's. */
private fun schemeEntries(scheme: String): Map<Int, SchemeEntry> {
    val entries = mutableMapOf<Int, StringBuilder>()
    var number = 0
    scheme.lineSequence().filterNot { it.isBlank() || SECTION.matches(it) }.forEach { line ->
        val starts = QUESTION.find(line)
        if (starts != null && starts.groupValues[1].toInt() == number + 1) {
            number++
            entries[number] = StringBuilder(starts.groupValues[2])
        } else {
            entries[number]?.append('\n')?.append(line)
        }
    }
    return entries.mapValues { (at, text) -> entry(Item(at, text)) }
}

/**
 * The questions of an imported paper with its mark scheme (T7.1.4). A question the scheme says nothing about has an
 * empty rubric, so it is shown and answered but not marked. Numbered "1.", options "(a)", marks "[2]" or "(2 marks)".
 */
fun pastPaper(
    paper: String,
    scheme: String?,
    source: QuestionSource,
): List<Question> {
    val entries = scheme?.let(::schemeEntries).orEmpty()
    return items(paper).map { question(it, entries[it.number], source) }
}

private fun question(
    item: Item,
    found: SchemeEntry?,
    source: QuestionSource,
): Question {
    val marks = item.marks ?: found?.points?.sumOf { it.marks } ?: 1
    val chosen = item.options.size > 1
    val first =
        found
            ?.points
            ?.firstOrNull()
            ?.text
            .orEmpty()
    val correct = if (chosen) correctOption(first, item.options) else null
    val points =
        when {
            correct != null -> listOf(RubricPoint(item.options[correct], marks))
            chosen -> emptyList()
            else -> capped(filled(item, found?.points.orEmpty(), marks), marks)
        }
    val type =
        when {
            chosen -> QuestionType.MCQ
            marks >= LONG_MARKS -> QuestionType.LONG
            else -> QuestionType.SHORT
        }
    return Question(
        id = "q${item.number}",
        type = type,
        text = item.text.toString().trim(),
        rubric = Rubric(points, found?.reject.orEmpty()),
        answerKey = correct?.let { item.options[it] } ?: found?.points?.joinToString("\n") { it.text }.orEmpty(),
        sources = listOf(source.copy(quote = item.text.lineSequence().first())),
        difficulty = Difficulty(if (marks >= LONG_MARKS) Level.ANALYSIS else Level.UNDERSTANDING, marks),
        options = if (chosen) item.options.toList() else emptyList(),
        correct = correct,
        alternatives = found?.accept.orEmpty(),
    )
}

/** The scheme names the right option by its letter or by its words. */
private fun correctOption(
    line: String,
    options: List<String>,
): Int? {
    val letter = ANSWER_LETTER.find(line)?.groupValues?.get(1)
    val byLetter = letter?.let { it.lowercase()[0] - 'a' }
    val byWords = options.indexOfFirst { it.equals(line.trim(), ignoreCase = true) }
    return byLetter?.takeIf { it in options.indices } ?: byWords.takeIf { it >= 0 }
}

/** A scheme that gives one answer for a question worth two means that answer is worth both. */
private fun filled(
    item: Item,
    points: List<RubricPoint>,
    marks: Int,
): List<RubricPoint> {
    val short = marks - points.sumOf { it.marks }
    // A question in parts may have an answer for only some of them in the scheme, so nothing is added.
    val only = points.singleOrNull()?.takeIf { short > 0 && item.partMarks == 0 } ?: return points
    return listOf(only.copy(marks = marks))
}

/** A scheme may list more ways to earn marks than the question is worth; the marks printed on the paper hold. */
private fun capped(
    points: List<RubricPoint>,
    marks: Int,
): List<RubricPoint> {
    var left = marks
    return points.map { point ->
        val given = point.marks.coerceAtMost(left)
        left -= given
        point.copy(marks = given, required = given > 0)
    }
}
