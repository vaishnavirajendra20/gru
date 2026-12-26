package com.gru.app.core.voice

/** The few things that can be said as an order rather than asked (plan T9.8.2). */
enum class VoiceCommand { EXPLAIN, SUMMARIZE, TEST_ME, SIMPLER, DEEPER, NEXT_STEP, SEND, STOP, REPEAT }

/**
 * Reads what was heard. Only a whole sentence that is one of these phrases is an order; anything else is the student's
 * own words, so a question that merely contains "stop" or "explain" is never acted on.
 */
object VoiceCommands {
    private val phrases: Map<String, VoiceCommand> =
        buildMap {
            fun put(
                command: VoiceCommand,
                vararg said: String,
            ) = said.forEach { put(it, command) }
            put(VoiceCommand.EXPLAIN, "explain this", "explain that", "explain this paragraph", "explain this part")
            put(VoiceCommand.SUMMARIZE, "summarise this", "summarize this", "summarise this page", "summarize this page")
            put(VoiceCommand.TEST_ME, "test me", "test me on this", "quiz me", "quiz me on this")
            put(VoiceCommand.SIMPLER, "simpler", "more simply", "explain it more simply", "say that more simply")
            put(VoiceCommand.DEEPER, "go deeper", "more detail", "explain it in more detail")
            put(VoiceCommand.NEXT_STEP, "next step", "show me the next step", "what is the next step", "what's the next step")
            put(VoiceCommand.SEND, "send", "send it", "ask it")
            put(VoiceCommand.STOP, "stop", "stop reading", "stop talking", "be quiet")
            put(VoiceCommand.REPEAT, "repeat", "repeat that", "say that again", "read that again", "read it to me")
        }

    private val pointing = Regex("""\b(this|these|that (paragraph|part|line|sentence|formula|equation|word|section))\b""")

    private fun plain(said: String) =
        said
            .lowercase()
            .replace(Regex("[^a-z' ]+"), " ")
            .split(' ')
            .filter { it.isNotBlank() && it != "please" }
            .joinToString(" ")

    fun parse(said: String): VoiceCommand? = phrases[plain(said)]

    /** Whether a question points at something on the screen, such as "what does this mean?". */
    fun pointsHere(said: String): Boolean = pointing.containsMatchIn(plain(said))
}
