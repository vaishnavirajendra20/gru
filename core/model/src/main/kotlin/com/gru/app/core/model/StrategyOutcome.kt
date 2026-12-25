package com.gru.app.core.model

/** What was seen after a strategy was used. An observation, not proof that the strategy caused it. */
enum class Observation { SHOWN, ASKED_SIMPLER, ASKED_DEEPER, SOLVED, NOT_YET }

/** [strategy] is "id@version"; no words of the student or of the file are kept (plan T5.8.4). */
data class StrategyOutcome(
    val strategy: String,
    val observation: Observation,
    val documentId: String,
    val at: Long,
)
