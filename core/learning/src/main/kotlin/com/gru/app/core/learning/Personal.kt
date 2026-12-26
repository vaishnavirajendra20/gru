package com.gru.app.core.learning

import com.gru.app.core.model.Depth
import com.gru.app.core.model.Observation
import com.gru.app.core.model.StrategyOutcome

private const val ASKS = 2

/** What the record changes about how one request is answered, each change with its reason in [because] (T10.9). */
data class Personal(
    val level: Depth? = null,
    val repeatedError: Boolean = false,
    val because: List<String> = emptyList(),
)

/**
 * Only what is about the words in hand is used: a topic named in them, a standing mistake on it, and what was asked for
 * before on the same file. Words that name no topic of the student's change nothing on the topic side.
 */
fun personalise(
    text: String,
    documentId: String,
    topics: List<Topic>,
    mistakes: List<MistakeHistory>,
    outcomes: List<StrategyOutcome>,
): Personal {
    val topic =
        mentioned(text, topics.map { it.concept }, 1)
            .firstOrNull()
            ?.let { named -> topics.first { it.concept.id == named.id } }
    val mistake = relevantMistakes(text, mistakes).firstOrNull { it.recurring }
    val (level, levelReason) = level(topic, documentId, outcomes)
    val mistakeReason =
        mistake?.let { "the same mistake has come up ${it.times} times on ${it.concept.name}, so that step is checked" }
    return Personal(level, mistake != null, listOfNotNull(levelReason, mistakeReason))
}

private fun level(
    topic: Topic?,
    documentId: String,
    outcomes: List<StrategyOutcome>,
): Pair<Depth?, String?> {
    val here = outcomes.filter { it.documentId == documentId }
    val simpler = here.count { it.observation == Observation.ASKED_SIMPLER } - here.count { it.observation == Observation.ASKED_DEEPER }
    val name = topic?.concept?.name
    return when {
        topic?.seemsHard == true -> {
            Depth.BEGINNER to "recent answers on $name were mostly wrong, so this is put more simply"
        }

        topic?.mastery?.state == MasteryState.DEMONSTRATED_NEW_CONTEXT -> {
            Depth.ADVANCED to "you have shown $name on your own, so conditions and assumptions are included"
        }

        simpler >= ASKS -> {
            Depth.BEGINNER to "you often ask for this file to be put more simply"
        }

        else -> {
            null to null
        }
    }
}
