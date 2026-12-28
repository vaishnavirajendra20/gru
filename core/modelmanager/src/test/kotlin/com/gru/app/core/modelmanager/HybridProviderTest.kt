package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.CloudClient
import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.common.AppResult
import com.gru.app.core.model.AppError
import com.gru.app.core.model.ChatMessage
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.model.CompletionReason
import com.gru.app.core.model.GenerationEvent
import com.gru.app.core.model.GenerationRequest
import com.gru.app.core.model.LoadConfig
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.model.Role
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private val DONE = GenerationEvent.Completed(CompletionReason.END_OF_TEXT)

private class Kept(
    var config: CloudConfig? = null,
    private val writable: Boolean = true,
) : CloudStore {
    override fun read() = config

    override fun write(config: CloudConfig): Boolean {
        if (writable) this.config = config
        return writable
    }

    override fun clear() {
        config = null
    }
}

private class Scripted : CloudClient {
    var events: List<GenerationEvent> = listOf(GenerationEvent.Token("from the cloud"), DONE)
    var asked = 0

    override suspend fun models(
        provider: CloudProvider,
        key: String,
    ) = AppResult.Ok(listOf("m"))

    override fun generate(
        config: CloudConfig,
        request: GenerationRequest,
    ) = flowOf(*events.toTypedArray()).also { asked++ }
}

class HybridProviderTest {
    private val local = FakeLanguageModelProvider()
    private val cloud = Scripted()
    private val kept = Kept(CloudConfig(CloudProvider.ANTHROPIC, "m", "secret-key"))
    private val access = CloudAccess(kept, cloud)
    private var online = true
    private val hybrid = HybridLanguageModelProvider(local, cloud, access, { online })

    private suspend fun loadLocal() {
        local.reply = { listOf("from the device") }
        local.load(ModelCatalogue.models.first().asset, File("unused"), LoadConfig(contextLength = 2048))
    }

    private suspend fun ask(preferDevice: Boolean = false): List<GenerationEvent> {
        val request = GenerationRequest(listOf(ChatMessage(Role.USER, "hi")), maxTokens = 50, preferDevice = preferDevice)
        val session = (hybrid.createSession() as AppResult.Ok).value
        return session.generate(request).toList()
    }

    private fun List<GenerationEvent>.text() = filterIsInstance<GenerationEvent.Token>().joinToString("") { it.text }

    private fun List<GenerationEvent>.by() = filterIsInstance<GenerationEvent.AnsweredBy>().map { it.cloud }

    @Test
    fun switchedOffNothingIsSent() =
        runTest {
            loadLocal()
            access.setEnabled(false)
            assertEquals("from the device", ask().text())
            assertEquals(0, cloud.asked)
        }

    @Test
    fun switchedOnTheCloudAnswersAndSaysSo() =
        runTest {
            loadLocal()
            val events = ask()
            assertEquals("from the cloud", events.text())
            assertEquals(listOf<String?>("Claude"), events.by())
            assertNull(access.state.value.problem)
        }

    @Test
    fun withNoNetworkTheDeviceAnswersWithoutTryingTheCloud() =
        runTest {
            loadLocal()
            online = false
            assertEquals("from the device", ask().text())
            assertEquals(0, cloud.asked)
        }

    @Test
    fun aFailureBeforeAnyTextFallsBackToTheDevice() =
        runTest {
            loadLocal()
            cloud.events = listOf(GenerationEvent.Failed(AppError.CloudKeyRefused))
            val events = ask()
            assertEquals("from the device", events.text())
            assertEquals(listOf<String?>(null), events.by())
            assertEquals(AppError.CloudKeyRefused, access.state.value.problem)
        }

    @Test
    fun anEmptyCloudReplyFallsBack() =
        runTest {
            loadLocal()
            cloud.events = listOf(DONE)
            assertEquals("from the device", ask().text())
        }

    @Test
    fun aFailureAfterTextIsReportedAndNotMixedWithTheDevice() =
        runTest {
            loadLocal()
            cloud.events = listOf(GenerationEvent.Token("half"), GenerationEvent.Failed(AppError.CloudUnavailable))
            val events = ask()
            assertEquals("half", events.text())
            assertEquals(GenerationEvent.Failed(AppError.CloudUnavailable), events.last())
            assertEquals(AppError.CloudUnavailable, access.state.value.problem)
        }

    @Test
    fun withoutALocalModelTheCloudWorksAndItsFailureIsShown() =
        runTest {
            assertEquals("from the cloud", ask().text())
            cloud.events = listOf(GenerationEvent.Failed(AppError.CloudLimit))
            assertEquals(listOf<GenerationEvent>(GenerationEvent.Failed(AppError.CloudLimit)), ask())
        }

    @Test
    fun offlineAfterARestartTheLocalModelIsLoadedForTheQuestion() =
        runTest {
            val waking = HybridLanguageModelProvider(local, cloud, access, { false }) { loadLocal() }
            val session = (waking.createSession() as AppResult.Ok).value
            val request = GenerationRequest(listOf(ChatMessage(Role.USER, "hi")), maxTokens = 50)
            assertEquals("from the device", session.generate(request).toList().text())
        }

    @Test
    fun aRequestThatPrefersTheDeviceStaysThere() =
        runTest {
            loadLocal()
            assertEquals("from the device", ask(preferDevice = true).text())
            assertEquals(0, cloud.asked)
        }

    @Test
    fun promptsAreSizedForTheLocalModel() =
        runTest {
            loadLocal()
            assertEquals(2048, hybrid.capabilities()?.contextLength)
            assertEquals("cloud:m", hybrid.capabilities()?.modelId)
        }

    @Test
    fun aKeyIsSavedOnlyAfterItAnswers() =
        runTest {
            access.remove()
            cloud.events = listOf(GenerationEvent.Failed(AppError.CloudKeyRefused))
            assertEquals(AppResult.Err(AppError.CloudKeyRefused), access.connect(CloudProvider.OPENAI, "bad", "m"))
            assertNull(kept.config)
            cloud.events = listOf(DONE)
            assertEquals(AppResult.Ok(Unit), access.connect(CloudProvider.OPENAI, " good ", "m"))
            assertEquals("good", kept.config?.key)
            assertTrue(access.state.value.enabled)
        }

    @Test
    fun withTheCloudOnTheTutorWorksWithNoModelFiles() {
        fun level(cloudOn: Boolean) = featureReport(emptyList(), cloudOn).first { it.feature == Feature.TUTOR }.level
        assertEquals(Level.OFF, level(false))
        assertEquals(Level.FULL, level(true))
    }

    @Test
    fun theKeyIsNotInAnyText() {
        assertTrue("secret-key" !in kept.config.toString())
        assertTrue("secret-key" !in access.state.value.toString())
    }
}
