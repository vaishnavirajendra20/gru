package com.gru.app.core.modelmanager

import com.gru.app.core.aiapi.FakeLanguageModelProvider
import com.gru.app.core.common.ContentFreeLogger
import com.gru.app.core.common.DispatcherProvider
import com.gru.app.core.device.DeviceMonitor
import com.gru.app.core.device.MemoryPressure
import com.gru.app.core.device.ThermalStatus
import com.gru.app.core.model.AppError
import com.gru.app.core.model.CatalogueModel
import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.ModelCatalogue
import com.gru.app.core.storage.FileStore
import com.gru.app.core.storage.StorageArea
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

@OptIn(ExperimentalCoroutinesApi::class)
class ModelManagerTest {
    @get:Rule val folder = TemporaryFolder()

    private val content = "a small stand-in for a model file".toByteArray()
    private val sha = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
    private val entry =
        ModelCatalogue.models.first().let {
            it.copy(asset = it.asset.copy(sizeBytes = content.size.toLong(), sha256 = sha))
        }
    private val id = entry.asset.id
    private val provider = FakeLanguageModelProvider()
    private var profile = DeviceProfile(8000, 4000, 20_000, 8, true, 34, true, null)
    private var free = Long.MAX_VALUE

    private val device =
        object : DeviceMonitor {
            override fun profile(benchmarkScore: Double?) = profile

            override fun batteryPercent(): Int? = null

            override val memoryPressure: Flow<MemoryPressure> = emptyFlow()
            override val powerSave: Flow<Boolean> = emptyFlow()
            override val thermalStatus: Flow<ThermalStatus> = emptyFlow()
        }

    private val inline =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        }

    private fun manager(model: CatalogueModel = entry): ModelManager {
        val store = FileStore(folder.root, reserveBytes = 10, freeSpace = { free }).also { it.ensureLayout() }
        val services = ModelServices(inline, { 1L }, ContentFreeLogger {})
        val loader = AcceleratedLoader(provider, store, "test")
        return ModelManager(listOf(model), store, loader, device, CoroutineScope(Dispatchers.Unconfined), services)
    }

    private fun ModelManager.status() = models.value.single()

    private val installed get() = File(folder.root, "${StorageArea.MODELS.folder}/$id/${entry.asset.version}/${entry.fileName}")

    private fun ready() =
        manager().also {
            runBlocking {
                it.acceptLicence(id).join()
                it.import(id) { content.inputStream() }.join()
            }
        }

    @Test
    fun importNeedsTheLicenceFirst() =
        runBlocking {
            val manager = manager()
            manager.import(id) { content.inputStream() }.join()
            assertEquals(AppError.LicenceNotAccepted, manager.status().error)
            assertFalse(installed.exists())
        }

    @Test
    fun acceptImportLoadAndUnload() =
        runBlocking {
            val manager = ready()
            assertEquals(ModelState.Installed, manager.status().state)
            manager.load(id).join()
            assertEquals(ModelState.Loaded, manager.status().state)
            assertNotNull(provider.capabilities())
            manager.unload().join()
            assertEquals(ModelState.Installed, manager.status().state)
            assertNull(provider.capabilities())
        }

    @Test
    fun acceptanceAndFileSurviveARestart() =
        runBlocking {
            ready()
            val again = manager()
            again.refresh().join()
            assertTrue(again.status().licenceAccepted)
            assertEquals(ModelState.Installed, again.status().state)
        }

    @Test
    fun wrongPartialAndOversizedFilesAreRejected() =
        runBlocking {
            val manager = manager()
            manager.acceptLicence(id).join()
            val wrong = content.copyOf().also { it[0] = 0 }
            for (bad in listOf(wrong, content.copyOf(5), content + 1)) {
                manager.import(id) { bad.inputStream() }.join()
                assertEquals(AppError.ModelCorrupt, manager.status().error)
                assertEquals(ModelState.NotInstalled, manager.status().state)
                assertFalse(installed.exists())
            }
            // The error is recoverable: the right file still goes in.
            manager.import(id) { content.inputStream() }.join()
            assertNull(manager.status().error)
            assertEquals(ModelState.Installed, manager.status().state)
        }

    @Test
    fun aBadImportKeepsTheInstalledFile() =
        runBlocking {
            val manager = ready()
            manager.import(id) { "nonsense".byteInputStream() }.join()
            assertEquals(content.toList(), installed.readBytes().toList())
            assertEquals(ModelState.Installed, manager.status().state)
        }

    @Test
    fun unreadableSourcesAreTypedErrors() =
        runBlocking {
            val manager = manager()
            manager.acceptLicence(id).join()
            val sources: List<() -> InputStream?> = listOf({ null }, { throw SecurityException() })
            for (source in sources) {
                manager.import(id, source).join()
                assertEquals(AppError.FileUnreadable, manager.status().error)
            }
        }

    @Test
    fun aFileDamagedAfterImportNeverReachesTheRuntime() =
        runBlocking {
            val manager = ready()
            installed.writeBytes(content.copyOf().also { it[0] = 0 })
            manager.load(id).join()
            assertEquals(AppError.ModelCorrupt, manager.status().error)
            assertNull(provider.capabilities())
            manager.remove(id).join()
            assertEquals(ModelState.NotInstalled, manager.status().state)
            assertFalse(installed.exists())
        }

    @Test
    fun loadRefusesWhenTheDeviceOrStorageCannotTakeIt() =
        runBlocking {
            val manager = ready()
            val good = profile
            val cases =
                listOf(
                    good.copy(totalRamMb = 3000) to AppError.ModelIncompatible,
                    good.copy(is64Bit = false) to AppError.ModelIncompatible,
                    good.copy(availableRamMb = 100) to AppError.OutOfMemory,
                )
            for ((bad, expected) in cases) {
                profile = bad
                manager.load(id).join()
                assertEquals(expected, manager.status().error)
                assertEquals(ModelState.Installed, manager.status().state)
            }
            profile = good
            free = 0
            manager.load(id).join()
            assertEquals(AppError.StorageFull, manager.status().error)
            assertNull(provider.capabilities())
        }

    @Test
    fun lowStorageBlocksAnImport() =
        runBlocking {
            val manager = manager()
            manager.acceptLicence(id).join()
            free = 0
            manager.import(id) { content.inputStream() }.join()
            assertEquals(AppError.StorageFull, manager.status().error)
            assertEquals(ModelState.NotInstalled, manager.status().state)
            assertFalse(installed.exists())
        }

    @Test
    fun aRuntimeFailureIsShownAndCanBeRetried() =
        runBlocking {
            val manager = ready()
            provider.failLoad = AppError.OutOfMemory
            manager.load(id).join()
            assertEquals(AppError.OutOfMemory, manager.status().error)
            assertEquals(ModelState.Installed, manager.status().state)
            provider.failLoad = null
            manager.load(id).join()
            assertEquals(ModelState.Loaded, manager.status().state)
            assertNull(manager.status().error)
        }
}
