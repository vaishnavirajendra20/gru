package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.aiapi.LanguageModelProvider
import com.gru.app.core.aiapi.ModelSession
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.Accelerator
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelAsset
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.storage.FileStore
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Speed and behaviour per accelerator are scripted; a missing speed means it fails to load. */
private class Hardware(
    private val inner: FakeLanguageModelProvider = FakeLanguageModelProvider(),
) : LanguageModelProvider by inner {
    var tokensPerSecond = mapOf(Accelerator.CPU to 10, Accelerator.GPU to 30)
    var answers = mapOf(Accelerator.GPU to "5")
    var crashOn: Accelerator? = null
    val loads = mutableListOf<Accelerator>()
    private var current = Accelerator.CPU

    override suspend fun load(
        asset: ModelAsset,
        file: File,
        config: LoadConfig,
    ): AppResult<Unit> {
        loads += config.accelerator
        current = config.accelerator
        check(current != crashOn) { "native crash" }
        if (current !in tokensPerSecond) return AppResult.Err(AppError.ModelCorrupt)
        return inner.load(asset, file, config)
    }

    override fun createSession(): AppResult<ModelSession> =
        AppResult.Ok(
            object : ModelSession {
                override fun generate(request: GenerationRequest) =
                    flow {
                        emit(GenerationEvent.Token(answers[current] ?: "5"))
                        emit(GenerationEvent.Metrics(1, tokensPerSecond.getValue(current), 0, 1000))
                        emit(GenerationEvent.Completed(CompletionReason.END_OF_TEXT))
                    }

                override fun close() = Unit
            },
        )
}

class AcceleratedLoaderTest {
    @get:Rule val folder = TemporaryFolder()

    private val asset =
        ModelCatalogue.models
            .first()
            .asset
            .copy(accelerators = setOf(Accelerator.CPU, Accelerator.GPU))
    private val hardware = Hardware()

    private fun loader(environment: String = "a") = AcceleratedLoader(hardware, FileStore(folder.root, reserveBytes = 0), environment)

    private suspend fun load(environment: String = "a"): Accelerator {
        hardware.loads.clear()
        assertNull(loader(environment).load(asset, File("unused"), LoadConfig(contextLength = 2048)))
        return hardware.loads.last()
    }

    @Test
    fun picksTheFasterOneAndRemembersIt() =
        runTest {
            assertEquals(Accelerator.GPU, load())
            assertEquals(Accelerator.GPU, load())
            assertEquals(listOf(Accelerator.GPU), hardware.loads)
        }

    @Test
    fun aSmallGainIsNotWorthIt() =
        runTest {
            hardware.tokensPerSecond = mapOf(Accelerator.CPU to 10, Accelerator.GPU to 11)
            assertEquals(Accelerator.CPU, load())
        }

    @Test
    fun aFailingOrGarbledAcceleratorFallsBackToTheCpu() =
        runTest {
            hardware.tokensPerSecond = mapOf(Accelerator.CPU to 10)
            assertEquals(Accelerator.CPU, load())
            hardware.tokensPerSecond = mapOf(Accelerator.CPU to 10, Accelerator.GPU to 90)
            assertEquals(Accelerator.CPU, load()) // not retried
            assertEquals(listOf(Accelerator.CPU), hardware.loads)
            hardware.answers = mapOf(Accelerator.GPU to "@@@@")
            assertEquals(Accelerator.CPU, load("after an update"))
        }

    @Test
    fun anUpdateTriesAgainAndALaterFailureStillFallsBack() =
        runTest {
            assertEquals(Accelerator.GPU, load())
            assertEquals(Accelerator.GPU, load("b"))
            assertEquals(listOf(Accelerator.CPU, Accelerator.GPU, Accelerator.GPU), hardware.loads)
            hardware.tokensPerSecond = mapOf(Accelerator.CPU to 10)
            assertEquals(Accelerator.CPU, load("b"))
        }

    @Test
    fun oneThatCrashedTheAppIsNotTriedAgain() =
        runTest {
            hardware.crashOn = Accelerator.GPU
            runCatching { load() }
            hardware.crashOn = null
            assertEquals(Accelerator.CPU, load())
            assertEquals(listOf(Accelerator.CPU), hardware.loads)
        }

    @Test
    fun aCpuFailureIsReportedAndBlamesNothing() =
        runTest {
            hardware.tokensPerSecond = emptyMap()
            val error = loader().load(asset, File("unused"), LoadConfig(contextLength = 2048))
            assertEquals(AppError.ModelCorrupt, error)
            hardware.tokensPerSecond = mapOf(Accelerator.CPU to 10, Accelerator.GPU to 30)
            assertEquals(Accelerator.GPU, load())
        }
}
