package com.gru.app.ai.cloud

import com.gru.app.core.common.AppResult
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

private object Real : DispatcherProvider {
    override val main = Dispatchers.Default
    override val io = Dispatchers.IO
    override val default = Dispatchers.Default
}

/** Answers one request with [reply] as it stands. With [hold] the connection is then left open. */
private class Server(
    status: Int,
    reply: String,
    hold: Boolean = false,
) : AutoCloseable {
    private val socket = ServerSocket(0)
    private var client: Socket? = null
    val request = StringBuilder()
    val url = "http://127.0.0.1:${socket.localPort}"

    init {
        thread(isDaemon = true) {
            runCatching {
                val accepted = socket.accept().also { client = it }
                val input = accepted.getInputStream().bufferedReader()
                var length = 0
                do {
                    val line = input.readLine().orEmpty()
                    request.appendLine(line)
                    if (line.startsWith("content-length:", ignoreCase = true)) length = line.substringAfter(':').trim().toInt()
                } while (line.isNotEmpty())
                repeat(length) { request.append(input.read().toChar()) }
                val head = "HTTP/1.1 $status X\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n"
                accepted.getOutputStream().apply {
                    write((head + reply).toByteArray())
                    flush()
                }
                if (!hold) accepted.close()
            }
        }
    }

    override fun close() {
        client?.close()
        socket.close()
    }
}

private val REQUEST =
    GenerationRequest(
        listOf(ChatMessage(Role.SYSTEM, "Be brief."), ChatMessage(Role.USER, "Hi")),
        maxTokens = 100,
    )

private const val CLAUDE_REPLY =
    "event: content_block_delta\n" +
        "data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"thinking_delta\",\"thinking\":\"hm\"}}\n\n" +
        "data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"Hel\"}}\n\n" +
        "data: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":\"lo\"}}\n\n" +
        "data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"max_tokens\"}}\n\n" +
        "data: {\"type\":\"message_stop\"}\n\n"

private const val OPENAI_REPLY =
    "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\",\"content\":\"\"},\"finish_reason\":null}]}\n\n" +
        "data: {\"choices\":[{\"delta\":{\"content\":\"Hello\"},\"finish_reason\":null}]}\n\n" +
        "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n" +
        "data: [DONE]\n\n"

class HttpCloudClientTest {
    private fun client(url: String) = HttpCloudClient(Real) { url }

    private fun ask(
        server: Server,
        provider: CloudProvider,
    ) = runBlocking { client(server.url).generate(CloudConfig(provider, "m", "k"), REQUEST).toList() }

    private fun List<GenerationEvent>.text() = filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }

    @Test
    fun readsAClaudeReply() {
        Server(200, CLAUDE_REPLY).use {
            val events = ask(it, CloudProvider.ANTHROPIC)
            assertEquals("Hello", events.text())
            assertEquals(GenerationEvent.Completed(CompletionReason.MAX_TOKENS), events.last())
            assertTrue(it.request.contains("x-api-key: k"))
            assertTrue(it.request.contains("\"system\":\"Be brief.\""))
            assertTrue("temperature" !in it.request)
        }
    }

    @Test
    fun readsAnOpenAiReply() {
        Server(200, OPENAI_REPLY).use {
            val events = ask(it, CloudProvider.OPENAI)
            assertEquals("Hello", events.text())
            assertEquals(GenerationEvent.Completed(CompletionReason.END_OF_TEXT), events.last())
            assertTrue(it.request.contains("Authorization: Bearer k"))
            assertTrue(it.request.contains("max_completion_tokens"))
        }
    }

    @Test
    fun aReplyCutOffIsAFailure() {
        Server(200, OPENAI_REPLY.substringBefore("data: [DONE]")).use {
            assertEquals(GenerationEvent.Failed(AppError.CloudUnavailable), ask(it, CloudProvider.OPENAI).last())
        }
    }

    @Test
    fun rubbishIsAFailure() {
        Server(200, "data: not json\n\n").use {
            assertEquals(listOf(GenerationEvent.Failed(AppError.CloudUnavailable)), ask(it, CloudProvider.ANTHROPIC))
        }
    }

    @Test
    fun statusCodesBecomeErrors() {
        mapOf(
            401 to AppError.CloudKeyRefused,
            429 to AppError.CloudLimit,
            404 to AppError.CloudModelRefused,
            529 to AppError.CloudUnavailable,
            302 to AppError.CloudUnavailable,
        ).forEach { (status, error) ->
            Server(status, "{}").use {
                assertEquals(listOf(GenerationEvent.Failed(error)), ask(it, CloudProvider.ANTHROPIC))
            }
        }
    }

    @Test
    fun noServerIsAFailureNotACrash() {
        val url = Server(200, "").use { it.url }
        val events = runBlocking { client(url).generate(CloudConfig(CloudProvider.OPENAI, "m", "k"), REQUEST).toList() }
        assertEquals(listOf(GenerationEvent.Failed(AppError.CloudUnavailable)), events)
    }

    @Test
    fun aKeyWithALineBreakIsRefused() {
        Server(200, OPENAI_REPLY).use {
            val events = runBlocking { client(it.url).generate(CloudConfig(CloudProvider.OPENAI, "m", "a\nb"), REQUEST).toList() }
            assertEquals(listOf(GenerationEvent.Failed(AppError.CloudKeyRefused)), events)
        }
    }

    /** Stop must end the request at once, not after the read times out. */
    @Test
    fun stoppingEndsAStalledReply() {
        Server(200, OPENAI_REPLY.substringBefore("data: {\"choices\":[{\"delta\":{},"), hold = true).use {
            runBlocking {
                withTimeout(10_000) {
                    client(it.url)
                        .generate(CloudConfig(CloudProvider.OPENAI, "m", "k"), REQUEST)
                        .first { event -> event is GenerationEvent.Token }
                }
            }
        }
    }

    @Test
    fun listsChatModelsNewestFirst() {
        val reply = """{"data":[{"id":"old","created":1},{"id":"text-embedding-3","created":3},{"id":"new","created":2}]}"""
        Server(200, reply).use {
            val models = runBlocking { client(it.url).models(CloudProvider.OPENAI, "k") }
            assertEquals(AppResult.Ok(listOf("new", "old")), models)
        }
    }
}
