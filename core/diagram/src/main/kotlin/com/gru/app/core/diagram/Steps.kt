package com.gru.app.core.diagram

private val NUMBERED = Regex("^\\s*(?:step\\s+)?(\\d{1,2})[.):]\\s+(.+)", RegexOption.IGNORE_CASE)
private val OPENING =
    Regex("^(?:first(?:ly)?|to begin|start by|begin by)\\b,?\\s*(.+)", RegexOption.IGNORE_CASE)
private val NEXT =
    Regex(
        "^(?:second(?:ly)?|third(?:ly)?|then|next|after that|afterwards|finally|lastly|last)\\b,?\\s*(.+)",
        RegexOption.IGNORE_CASE,
    )
private val THEN_INSIDE = Regex(",?\\s+(?:and )?then\\s+", RegexOption.IGNORE_CASE)
private val CHOICE =
    Regex("^if (.+?), (?:then )?(.+?)(?:;\\s*|\\.\\s*)?(?:otherwise|if not|else),?\\s*(.+)", RegexOption.IGNORE_CASE)
private val YEAR = Regex("\\b(1[5-9]\\d\\d|20\\d\\d)\\b")
private const val FEWEST_STEPS = 2

/** One step of a process as a file words it. A step with [yes] and [no] is a choice. */
data class Step(
    val text: String,
    val passage: Passage,
    val sentence: String,
    val yes: String? = null,
    val no: String? = null,
)

/** A year and what the file says happened in it. */
data class Event(
    val year: Int,
    val text: String,
    val passage: Passage,
    val sentence: String,
)

/** Finds processes and dates that a file writes out in order (plan T9.4.1, T9.4.3). */
object Sequences {
    /** The longest process written out: numbered lines, "first … then", or one sentence with "then". */
    fun steps(passages: List<Passage>): List<Step> {
        val candidates = passages.flatMap { listOfNotNull(numbered(it), worded(it)) } + passages.flatMap(::chained)
        return candidates.filter { it.size >= FEWEST_STEPS }.maxByOrNull { it.size }.orEmpty()
    }

    fun events(passages: List<Passage>): List<Event> =
        passages
            .flatMap { passage ->
                sentences(passage.text).mapNotNull { sentence ->
                    YEAR.find(sentence)?.let { Event(it.value.toInt(), sentence, passage, sentence) }
                }
            }.sortedBy { it.year }

    private fun numbered(passage: Passage): List<Step>? {
        val steps = mutableListOf<Step>()
        passage.text.lines().forEach { line ->
            val match = NUMBERED.find(line) ?: return@forEach
            if (match.groupValues[1].toInt() == steps.size + 1) steps += step(match.groupValues[2], passage)
        }
        return steps.takeIf { it.isNotEmpty() }
    }

    private fun worded(passage: Passage): List<Step>? {
        val steps = mutableListOf<Step>()
        sentences(passage.text).forEach { sentence ->
            val opening = OPENING.find(sentence)
            if (opening != null) {
                steps.clear()
                steps += step(opening.groupValues[1], passage, sentence)
            } else if (steps.isNotEmpty()) {
                val next = NEXT.find(sentence)
                if (next != null) {
                    steps += step(next.groupValues[1], passage, sentence)
                } else if (CHOICE.containsMatchIn(sentence)) {
                    steps += step(sentence, passage)
                }
            }
        }
        return steps.takeIf { it.isNotEmpty() }
    }

    private fun chained(passage: Passage): List<List<Step>> =
        sentences(passage.text).map { sentence ->
            sentence.split(THEN_INSIDE).map { step(it, passage, sentence) }
        }

    private fun step(
        text: String,
        passage: Passage,
        sentence: String = text,
    ): Step {
        val plain = text.trim().trimEnd('.')
        val choice = CHOICE.find(plain) ?: return Step(plain.replaceFirstChar { it.uppercase() }, passage, sentence)
        val (question, yes, no) = choice.destructured
        return Step(
            question.replaceFirstChar { it.uppercase() } + "?",
            passage,
            sentence,
            yes.trim().trimEnd('.'),
            no.trim().trimEnd('.'),
        )
    }
}
