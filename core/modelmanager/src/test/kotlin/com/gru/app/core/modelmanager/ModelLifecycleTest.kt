package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.EmbedKind
import com.gru.app.core.aiapi.EmbeddingProvider
import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.device.MemoryPressure
import com.gru.app.core.device.ThermalStatus
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.Role
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ModelLifecycleTest {
    private val asset = ModelCatalogue.models.first().asset
    private val runtime = FakeLanguageModelProvider()
    private var freeRamMb = 4000
    private var battery: Int? = null
    private var marked: String? = null

    private val memory = MutableSharedFlow<MemoryPressure>()
    private val heat = MutableSharedFlow<ThermalStatus>()

    private val device =
        object : DeviceMonitor {
            override fun profile(benchmarkScore: Double?) = DeviceProfile(8000, freeRamMb, 20_000, 8, true, 34, true, null)

            override fun batteryPercent() = battery

            override val memoryPressure = memory
            override val powerSave = MutableSharedFlow<Boolean>()
            override val thermalStatus = heat
        }

    private val marker =
        object : LoadMarker {
            override fun set(modelId: String) {
                marked = modelId
            }

            override fun clear() {
                marked = null
            }

            override fun read() = marked
        }

    private val request = GenerationRequest(listOf(ChatMessage(Role.USER, "hi")), maxTokens = 8)

    private fun TestScope.lifecycle() =
        ModelLifecycle(runtime, device, backgroundScope, marker, LifecyclePolicy(idleMs = 1000, savingIdleMs = 100))
            .also {
                it.watch()
                runCurrent()
            }

    private suspend fun ModelLifecycle.load() = load(asset, File("unused"), LoadConfig(contextLength = 2048))

    private suspend fun ModelLifecycle.ask(asked: GenerationRequest = request): List<GenerationEvent> =
        (createSession() as AppResult.Ok).value.use { it.generate(asked).toList() }

    @Test
    fun aBorrowedModelGivesWayToTheOneThatWasWanted() =
        runTest {
            val model = lifecycle()
            model.load()
            val writer = asset.copy(id = "writer")
            val during =
                model.borrowing(writer, File("unused"), LoadConfig(contextLength = 2048)) { model.status.value.modelId }
            assertEquals("writer", during)
            assertEquals(asset.id, model.status.value.modelId)
            assertTrue(model.ask().isNotEmpty())
            assertEquals(asset.id, marked)
        }

    @Test
    fun embeddingWaitsUntilTheLanguageModelIsFree() =
        runTest {
            val model = lifecycle()
            var embedded = 0
            val inner =
                object : EmbeddingProvider {
                    override val modelId = "m"
                    override val modelVersion = "1"
                    override val dimensions = 1
                    override val maxTokens = 8

                    override fun countTokens(text: String) = text.length

                    override suspend fun embed(
                        texts: List<String>,
                        kind: EmbedKind,
                    ) = AppResult.Ok(texts.map { floatArrayOf(1f) }).also { embedded++ }
                }
            val provider = ScheduledEmbeddingProvider(inner, model)
            val busy = CompletableDeferred<Unit>()
            val language = async { model.alone { busy.await() } }
            val vectors = async { provider.embed(listOf("a"), EmbedKind.PASSAGE) }
            provider.embed(emptyList(), EmbedKind.PASSAGE)
            runCurrent()
            assertEquals(1, embedded)
            busy.complete(Unit)
            language.await()
            vectors.await()
            assertEquals(2, embedded)
        }

    @Test
    fun memoryPressureUnloadsAndTheNextRequestLoadsAgain() =
        runTest {
            val model = lifecycle()
            model.load()
            memory.emit(MemoryPressure.CRITICAL)
            runCurrent()
            assertNull(runtime.capabilities())
            assertEquals(UnloadReason.MEMORY, model.status.value.paused)
            assertNull(marked)
            assertEquals(2048, model.capabilities()?.contextLength)
            assertTrue(model.ask().last() is GenerationEvent.Completed)
            assertEquals(LifecycleState.READY, model.status.value.state)
            assertEquals(asset.id, marked)
        }

    @Test
    fun heatUnloadsButOnlyWhenCritical() =
        runTest {
            val model = lifecycle()
            model.load()
            heat.emit(ThermalStatus.SEVERE)
            runCurrent()
            assertEquals(LifecycleState.READY, model.status.value.state)
            heat.emit(ThermalStatus.CRITICAL)
            runCurrent()
            assertEquals(UnloadReason.HEAT, model.status.value.paused)
        }

    @Test
    fun aHotDeviceCutsLongRepliesShorterButNotConstrainedOnes() =
        runTest {
            val lifecycle = lifecycle()
            lifecycle.load()
            heat.emit(ThermalStatus.SEVERE)
            runCurrent()

            lifecycle.ask(request.copy(maxTokens = 384))
            lifecycle.ask(request.copy(maxTokens = 384, outputSchema = "{}"))
            heat.emit(ThermalStatus.NONE)
            runCurrent()
            lifecycle.ask(request.copy(maxTokens = 384))

            assertEquals(listOf(256, 384, 384), runtime.requests.map { it.maxTokens })
        }

    @Test
    fun idleUnloadsSoonerOnLowBattery() =
        runTest {
            val model = lifecycle()
            model.load()
            advanceTimeBy(999)
            assertEquals(LifecycleState.READY, model.status.value.state)
            advanceTimeBy(2)
            assertEquals(UnloadReason.IDLE, model.status.value.paused)
            battery = 10
            model.ask()
            advanceTimeBy(101)
            assertEquals(LifecycleState.UNLOADED, model.status.value.state)
        }

    @Test
    fun requestsRunOneAtATimeAndUnloadingWaitsForThem() =
        runTest {
            val model = lifecycle()
            model.load()
            runtime.tokenDelayMs = 100
            runtime.reply = { listOf("a", "b") }
            val first = async { model.ask() }
            val second = async { model.ask() }
            advanceTimeBy(50)
            assertEquals(1, runtime.requests.size)
            memory.emit(MemoryPressure.LOW)
            runCurrent()
            assertEquals(LifecycleState.BUSY, model.status.value.state)
            assertTrue(first.await().last() is GenerationEvent.Completed)
            assertTrue(second.await().last() is GenerationEvent.Completed)
            assertEquals(0, runtime.openSessions)
        }

    @Test
    fun manyLoadsAndUnloadsLeaveNothingBehind() =
        runTest {
            val model = lifecycle()
            repeat(50) {
                model.load()
                model.ask()
                model.unload()
            }
            assertNull(runtime.capabilities())
            assertNull(model.capabilities())
            assertNull(marked)
            assertEquals(0, runtime.openSessions)
            assertEquals(LifecycleState.UNLOADED, model.status.value.state)
        }

    @Test
    fun aReloadWithoutEnoughMemoryFailsAndCanBeTriedAgain() =
        runTest {
            val model = lifecycle()
            model.load()
            memory.emit(MemoryPressure.CRITICAL)
            runCurrent()
            freeRamMb = 100
            assertEquals(listOf(GenerationEvent.Failed(AppError.OutOfMemory)), model.ask())
            freeRamMb = 4000
            assertTrue(model.ask().last() is GenerationEvent.Completed)
        }

    @Test
    fun aMarkerLeftByADeadProcessIsReportedUntilTheNextLoad() =
        runTest {
            marked = asset.id
            val model = lifecycle()
            assertEquals(asset.id, model.status.value.interrupted)
            assertNull(model.capabilities())
            model.load()
            assertNull(model.status.value.interrupted)
        }
}
