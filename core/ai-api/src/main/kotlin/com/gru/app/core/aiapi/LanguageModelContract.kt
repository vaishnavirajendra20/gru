package com.gru.app.core.aiapi

import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.Role
import com.gru.app.core.model.SamplingParams
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import java.io.File

/**
 * What every [LanguageModelProvider] must do. Returns the rules broken (empty when it conforms), so the same suite
 * runs in host tests and on a device without a test framework here. Leaves the provider unloaded.
 */
suspend fun languageModelContract(
    provider: LanguageModelProvider,
    asset: ModelAsset,
    file: File,
    config: LoadConfig,
): List<String> {
    val broken = mutableListOf<String>()

    fun rule(
        holds: Boolean,
        text: String,
    ) {
        if (!holds) broken += text
    }

    provider.unload()
    rule(provider.capabilities() == null, "capabilities before load")
    rule(provider.createSession() == AppResult.Err(AppError.ModelMissing), "session before load is ModelMissing")

    rule(provider.load(asset, file, config) is AppResult.Ok, "load succeeds")
    rule(provider.capabilities()?.contextLength == config.contextLength, "context length is what was asked")
    rule(provider.capabilities()?.modelId == asset.id, "capabilities name the model")
    val short = (provider.countTokens("one two") as? AppResult.Ok)?.value ?: 0
    val long = (provider.countTokens("one two three four five six") as? AppResult.Ok)?.value ?: 0
    rule(short in 1..long, "token counts grow with the text")

    val request =
        GenerationRequest(
            listOf(ChatMessage(Role.USER, "Count from one to ten.")),
            maxTokens = 32,
            sampling = SamplingParams(temperature = 0.0),
        )
    val session = provider.createSession()
    if (session is AppResult.Ok) {
        session.value.use {
            val events = it.generate(request).toList()
            val ends = events.count { e -> e is GenerationEvent.Completed || e is GenerationEvent.Failed }
            rule(ends == 1 && events.last() is GenerationEvent.Completed, "one Completed, last")
            rule(events.any { e -> e is GenerationEvent.Token }, "text is streamed")
            it.generate(request).first { e -> e is GenerationEvent.Token }
            rule(it.generate(request).toList().last() is GenerationEvent.Completed, "works again after a cancel")
        }
    } else {
        broken += "session after load"
    }

    provider.unload()
    rule(provider.capabilities() == null, "capabilities after unload")
    return broken
}
