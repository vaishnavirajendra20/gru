package com.gru.app.core.aiapi

import com.gru.app.core.model.AppError
import com.gru.app.core.model.UntrustedText
import kotlinx.coroutines.flow.Flow

// Voice and maths-tool providers (plan sections 8.1 and 8.6). There is no cloud provider (D-018).

class AudioChunk(
    val samples: ShortArray,
    val sampleRate: Int,
)

sealed interface TranscriptEvent {
    data class Partial(
        val text: UntrustedText,
    ) : TranscriptEvent

    data class Final(
        val text: UntrustedText,
        val confidence: Float,
        /** Words the recognizer was not sure of, for the student to check. */
        val unsure: List<String> = emptyList(),
    ) : TranscriptEvent

    data class Failed(
        val error: AppError,
    ) : TranscriptEvent
}

interface SpeechRecognitionProvider {
    /** True when it works without a network; the app requires it. */
    val offline: Boolean

    /** Ends with [TranscriptEvent.Final] or [TranscriptEvent.Failed] after [audio] completes. Cancel to stop. */
    fun transcribe(audio: Flow<AudioChunk>): Flow<TranscriptEvent>
}

data class VoiceId(
    val value: String,
)

sealed interface SpeechEvent {
    data object Started : SpeechEvent

    data object Finished : SpeechEvent

    /** Stopped by something else, such as a call; [SpeechSynthesisProvider.resume] carries on. */
    data object Interrupted : SpeechEvent

    /** The characters of the text now being said, where the engine tells. */
    data class Word(
        val range: IntRange,
    ) : SpeechEvent

    data class Failed(
        val error: AppError,
    ) : SpeechEvent
}

interface SpeechSynthesisProvider {
    /** The voices that work without a network; empty when there is none. */
    suspend fun voices(): List<VoiceId>

    /** Starts with [SpeechEvent.Started] unless it fails; ends with [SpeechEvent.Finished] or [SpeechEvent.Failed]. */
    fun speak(
        text: String,
        voice: VoiceId?,
        rate: Float,
    ): Flow<SpeechEvent>

    fun pause()

    fun resume()

    fun stop()
}

/** The allow-list of the verification engine; nothing else can be asked for. */
enum class MathTool { SOLVE, SIMPLIFY, EVALUATE, COMPARE, CHECK_STEP, CONVERT_UNITS, PLOT, STATS, RUN_CODE }

data class ToolRequest(
    val tool: MathTool,
    /** JSON, validated against the tool's schema before use. */
    val args: String,
    val timeoutMs: Long,
)

data class ToolResult(
    val ok: Boolean,
    val result: String? = null,
    /** True only when the engine proved or checked the result; never set from model output. */
    val verified: Boolean = false,
    val explanation: String? = null,
    val error: AppError? = null,
)

interface MathProvider {
    suspend fun run(request: ToolRequest): ToolResult
}
