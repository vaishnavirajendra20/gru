package com.gru.app.ai.litert

import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.Role
import com.gru.app.core.model.SamplingParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile

/**
 * One reply on a fresh conversation built from the request's messages. The last message must be the student's (or
 * app's) turn. If the collector goes away or a stop sequence appears, the native generation is cancelled.
 */
@Suppress("TooGenericExceptionCaught") // native code: every failure must become a typed event
internal fun reply(
    engine: Engine,
    request: GenerationRequest,
): Flow<GenerationEvent> =
    flow {
        val last = request.messages.lastOrNull()
        if (last == null || last.role != Role.USER) {
            emit(GenerationEvent.Failed(com.gru.app.core.model.AppError.InvalidOutput))
            return@flow
        }
        var conversation: Conversation? = null
        var finished = false
        try {
            conversation = engine.createConversation(conversationConfig(request))
            finished = stream(conversation, request, last.text)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            emit(GenerationEvent.Failed(errorFor(failure, whileLoading = false)))
        } finally {
            conversation?.let {
                if (!finished) it.cancelProcess()
                it.close()
            }
        }
    }

/** Returns true when the runtime finished by itself, false when it still has to be cancelled. */
@OptIn(ExperimentalApi::class)
private suspend fun FlowCollector<GenerationEvent>.stream(
    conversation: Conversation,
    request: GenerationRequest,
    prompt: String,
): Boolean {
    val stops = StopSequences(request.stopSequences)
    val started = System.nanoTime()
    var firstTokenMs = 0L
    conversation
        .sendMessageStream(
            prompt,
            mapOf("enable_thinking" to false),
            responseFormat = request.outputSchema?.let { ResponseFormat.json(it) },
        ).takeWhile { message ->
            val piece = stops.accept(message.toString())
            if (piece.isNotEmpty()) {
                if (firstTokenMs == 0L) firstTokenMs = millisSince(started)
                emit(GenerationEvent.Token(piece))
            }
            !stops.stopped
        }.collect {}
    stops.flush().takeIf { it.isNotEmpty() }?.let { emit(GenerationEvent.Token(it)) }

    var outputTokens = 0
    if (!stops.stopped) {
        val info = conversation.getBenchmarkInfo()
        outputTokens = info.lastDecodeTokenCount
        emit(
            GenerationEvent.Metrics(info.lastPrefillTokenCount, outputTokens, firstTokenMs, millisSince(started)),
        )
    }
    val reason =
        when {
            stops.stopped -> CompletionReason.STOP_SEQUENCE
            outputTokens >= request.maxTokens -> CompletionReason.MAX_TOKENS
            else -> CompletionReason.END_OF_TEXT
        }
    emit(GenerationEvent.Completed(reason))
    return !stops.stopped
}

@OptIn(ExperimentalApi::class)
private fun conversationConfig(request: GenerationRequest): ConversationConfig {
    val history = request.messages.dropLast(1)
    val system = history.filter { it.role == Role.SYSTEM }.joinToString("\n") { it.text }
    return ConversationConfig(
        systemInstruction = system.takeIf { it.isNotEmpty() }?.let { Contents.of(it) },
        initialMessages =
            history.filter { it.role != Role.SYSTEM }.map {
                if (it.role == Role.USER) Message.user(it.text) else Message.model(it.text)
            },
        samplerConfig = samplerFor(request.sampling),
        maxOutputToken = request.maxTokens,
        enableResponseFormat = request.outputSchema != null,
    )
}

/** Temperature zero means "always the most likely token", which the runtime expresses as top-k 1. */
private fun samplerFor(sampling: SamplingParams) =
    SamplerConfig(
        topK = if (sampling.temperature == 0.0) 1 else sampling.topK,
        topP = sampling.topP,
        temperature = sampling.temperature,
        seed = sampling.seed ?: 0,
    )

private fun millisSince(startNanos: Long): Long = (System.nanoTime() - startNanos) / NANOS_PER_MILLI

private const val NANOS_PER_MILLI = 1_000_000L
