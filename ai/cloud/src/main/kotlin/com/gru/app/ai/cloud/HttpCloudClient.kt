package com.gru.app.ai.cloud

import com.gru.app.core.aiapi.CloudClient
import com.gru.app.core.common.AppResult
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private val SERVERS =
    mapOf(
        CloudProvider.ANTHROPIC to "https://api.anthropic.com",
        CloudProvider.OPENAI to "https://api.openai.com",
    )

private const val CONNECT_MS = 10_000
private const val READ_MS = 45_000

/** [server] is replaced only by tests. */
class HttpCloudClient(
    private val dispatchers: DispatcherProvider,
    private val server: (CloudProvider) -> String = { SERVERS.getValue(it) },
) : CloudClient {
    override suspend fun models(
        provider: CloudProvider,
        key: String,
    ): AppResult<List<String>> =
        withContext(dispatchers.io) {
            try {
                val connection = open(provider, Wire.modelsPath(provider), key)
                try {
                    val status = connection.responseCode
                    if (status != HttpURLConnection.HTTP_OK) {
                        AppResult.Err(Wire.errorFor(status))
                    } else {
                        val reply = connection.inputStream.bufferedReader().use { it.readText() }
                        Wire.models(provider, reply)?.let { AppResult.Ok(it) } ?: AppResult.Err(AppError.CloudUnavailable)
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (_: IOException) {
                AppResult.Err(AppError.CloudUnavailable)
            } catch (_: IllegalArgumentException) {
                // A key with a line break or other character that cannot go in a header.
                AppResult.Err(AppError.CloudKeyRefused)
            }
        }

    override fun generate(
        config: CloudConfig,
        request: GenerationRequest,
    ): Flow<GenerationEvent> =
        channelFlow {
            var connection: HttpURLConnection? = null
            // A blocked read does not notice cancellation; closing the connection ends it.
            val watcher =
                launch(dispatchers.io) {
                    try {
                        awaitCancellation()
                    } finally {
                        connection?.disconnect()
                    }
                }
            withContext(dispatchers.io) {
                try {
                    val opened = open(config.provider, Wire.chatPath(config.provider), config.key)
                    connection = opened
                    opened.requestMethod = "POST"
                    opened.doOutput = true
                    opened.setRequestProperty("content-type", "application/json")
                    val body = Wire.body(config.provider, config.model, request)
                    opened.outputStream.use { it.write(body.toByteArray()) }
                    val status = opened.responseCode
                    if (status != HttpURLConnection.HTTP_OK) {
                        send(GenerationEvent.Failed(Wire.errorFor(status)))
                        return@withContext
                    }
                    stream(opened, config.provider)
                } catch (_: IOException) {
                    currentCoroutineContext().ensureActive()
                    send(GenerationEvent.Failed(AppError.CloudUnavailable))
                } catch (_: IllegalArgumentException) {
                    send(GenerationEvent.Failed(AppError.CloudKeyRefused))
                } finally {
                    connection?.disconnect()
                }
            }
            watcher.cancel()
        }

    /** A stream that stops without its end mark was cut off. */
    private suspend fun ProducerScope<GenerationEvent>.stream(
        connection: HttpURLConnection,
        provider: CloudProvider,
    ) {
        var reason = CompletionReason.END_OF_TEXT
        var ended = false
        connection.inputStream.bufferedReader().use { reader ->
            var line = reader.readLine()
            while (line != null && !ended) {
                currentCoroutineContext().ensureActive()
                val piece = Wire.piece(provider, line)
                if (piece?.error != null) throw IOException("stream error")
                piece?.text?.let { send(GenerationEvent.Token(it)) }
                reason = piece?.reason ?: reason
                ended = piece?.end == true
                if (!ended) line = reader.readLine()
            }
        }
        send(if (ended) GenerationEvent.Completed(reason) else GenerationEvent.Failed(AppError.CloudUnavailable))
    }

    /** Redirects are not followed, so that the key is never sent anywhere else. */
    private fun open(
        provider: CloudProvider,
        path: String,
        key: String,
    ): HttpURLConnection {
        val connection = URL(server(provider) + path).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = CONNECT_MS
        connection.readTimeout = READ_MS
        Wire.headers(provider, key).forEach { (name, value) -> connection.setRequestProperty(name, value) }
        return connection
    }
}
