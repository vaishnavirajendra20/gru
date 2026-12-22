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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

class ModelVersionsTest {
    @get:Rule val folder = TemporaryFolder()

    private val oldBytes = ByteArray(20_000) { 1 }
    private val newBytes = ByteArray(30_000) { (it % 251).toByte() }
    private val base = ModelCatalogue.models.first()

    private fun release(
        version: String,
        bytes: ByteArray,
    ): CatalogueModel {
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return base.copy(asset = base.asset.copy(version = version, sizeBytes = bytes.size.toLong(), sha256 = sha))
    }

    private val old = release("v1", oldBytes)
    private val new = release("v2", newBytes).copy(older = listOf(old))
    private val id = base.asset.id
    private var profile = DeviceProfile(8000, 4000, 20_000, 8, true, 34, true, null)

    private val device =
        object : DeviceMonitor {
            override fun profile(benchmarkScore: Double?) = profile

            override fun batteryPercent(): Int? = null

            override val memoryPressure = emptyFlow<MemoryPressure>()
            override val powerSave = emptyFlow<Boolean>()
            override val thermalStatus = emptyFlow<ThermalStatus>()
        }

    private val inline =
        object : DispatcherProvider {
            override val main = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
            override val io = Dispatchers.Unconfined
        }

    private fun manager(model: CatalogueModel): ModelManager {
        val store = FileStore(folder.root, reserveBytes = 0, freeSpace = { Long.MAX_VALUE }).also { it.ensureLayout() }
        val loader = AcceleratedLoader(FakeLanguageModelProvider(), store, "test")
        val services = ModelServices(inline, { 1L }, ContentFreeLogger {})
        return ModelManager(listOf(model), store, loader, device, CoroutineScope(Dispatchers.Unconfined), services)
    }

    private fun ModelManager.status() = models.value.single()

    private fun ModelManager.put(source: () -> InputStream) = runBlocking { import(id, source).join() }

    private fun file(
        version: String,
        suffix: String = "",
    ) = File(folder.root, "models/$id/$version/${base.fileName}$suffix")

    /** Gives [bytes] up to [stopAt], then fails like a pulled USB stick. */
    private fun broken(
        bytes: ByteArray,
        stopAt: Int,
    ) = object : InputStream() {
        private var at = 0

        override fun read(): Int = if (at >= stopAt) throw IOException("gone") else bytes[at++].toInt() and 0xff
    }

    @Test
    fun anInterruptedImportCarriesOnWhereItStopped() {
        val manager = manager(new)
        runBlocking { manager.acceptLicence(id).join() }
        manager.put { broken(newBytes, 12_000) }
        assertEquals(AppError.FileUnreadable, manager.status().error)
        assertEquals(12_000, file("v2", ".part").length().toInt())
        manager.put { newBytes.inputStream() }
        assertEquals(ModelState.Installed, manager.status().state)
        assertTrue(file("v2").readBytes().contentEquals(newBytes))
        assertFalse(file("v2", ".part").exists())
    }

    @Test
    fun aPartFromAnotherFileIsNotTrusted() {
        val manager = manager(new)
        runBlocking { manager.acceptLicence(id).join() }
        manager.put { broken(ByteArray(30_000) { 9 }, 12_000) }
        manager.put { newBytes.inputStream() }
        assertNull(manager.status().error)
        assertTrue(file("v2").readBytes().contentEquals(newBytes))
    }

    @Test
    fun anUpdateKeepsTheOldVersionAndCanBeRolledBack() {
        val before = manager(old)
        runBlocking { before.acceptLicence(id).join() }
        before.put { oldBytes.inputStream() }

        val after = manager(new)
        runBlocking { after.refresh().join() }
        assertTrue(after.status().updateAvailable)
        assertEquals(
            "v1",
            after
                .status()
                .active.asset.version,
        )

        after.put { newBytes.inputStream() }
        assertEquals(
            "v2",
            after
                .status()
                .active.asset.version,
        )
        assertEquals(
            "v1",
            after
                .status()
                .other
                ?.asset
                ?.version,
        )

        runBlocking {
            after.switchVersion(id).join()
            after.load(id).join()
        }
        assertEquals(
            "v1",
            after
                .status()
                .active.asset.version,
        )
        assertEquals(ModelState.Loaded, after.status().state)

        runBlocking {
            after.unload().join()
            after.removeOther(id).join()
        }
        assertFalse(file("v2").exists())
        assertTrue(file("v1").isFile)
        assertNull(after.status().other)
    }

    @Test
    fun aMemoryWarningBlocksUntilOverriddenButAnUnsupportedDeviceAlwaysDoes() {
        val manager = manager(new)
        runBlocking { manager.acceptLicence(id).join() }
        manager.put { newBytes.inputStream() }
        profile = profile.copy(availableRamMb = 100)
        runBlocking { manager.refresh().join() }
        assertEquals(Fit.LOW_MEMORY_NOW, manager.status().fit)
        assertTrue(manager.status().recommended)
        runBlocking { manager.load(id).join() }
        assertEquals(AppError.OutOfMemory, manager.status().error)
        runBlocking { manager.load(id, anyway = true).join() }
        assertEquals(ModelState.Loaded, manager.status().state)

        profile = profile.copy(is64Bit = false)
        runBlocking { manager.load(id, anyway = true).join() }
        assertEquals(AppError.ModelIncompatible, manager.status().error)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aCatalogueNameThatLeavesItsFolderIsRefused() {
        val text = requireNotNull(ModelCatalogue::class.java.getResourceAsStream("/model_catalog.json")).reader().readText()
        ModelCatalogue.parse(text.replace("8d42ab5f", "../up"))
    }
}
