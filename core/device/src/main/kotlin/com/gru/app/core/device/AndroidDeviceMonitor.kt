package com.gru.app.core.device

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.gru.app.core.model.DeviceProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

class AndroidDeviceMonitor(
    private val context: Context,
) : DeviceMonitor {
    private val power get() = context.getSystemService(PowerManager::class.java)

    override fun profile(benchmarkScore: Double?): DeviceProfile {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        return DeviceProfile(
            totalRamMb = megabytes(memory.totalMem),
            availableRamMb = megabytes(memory.availMem),
            freeStorageMb = megabytes(StatFs(context.filesDir.path).availableBytes),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            thermalStatusSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            benchmarkScore = benchmarkScore,
        )
    }

    override fun batteryPercent(): Int? =
        context
            .getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            .takeIf { it in 0..PERCENT }

    override fun charging(): Boolean = context.getSystemService(BatteryManager::class.java).isCharging

    override val memoryPressure: Flow<MemoryPressure> =
        memoryPressureFlow { onTrim ->
            val callbacks =
                object : ComponentCallbacks2 {
                    override fun onTrimMemory(level: Int) = onTrim(level)

                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    @Deprecated("Deprecated in Android")
                    override fun onLowMemory() = onTrim(TrimLevel.COMPLETE)
                }
            context.registerComponentCallbacks(callbacks)
            return@memoryPressureFlow { context.unregisterComponentCallbacks(callbacks) }
        }

    override val powerSave: Flow<Boolean> =
        callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(power.isPowerSaveMode)
                    }
                }
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            trySend(power.isPowerSaveMode)
            awaitClose { context.unregisterReceiver(receiver) }
        }

    override val thermalStatus: Flow<ThermalStatus> =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            flowOf(ThermalStatus.UNKNOWN)
        } else {
            callbackFlow {
                val listener = PowerManager.OnThermalStatusChangedListener { trySend(thermalFor(it)) }
                power.addThermalStatusListener(ContextCompat.getMainExecutor(context), listener)
                awaitClose { power.removeThermalStatusListener(listener) }
            }
        }

    private fun megabytes(bytes: Long): Int = (bytes / BYTES_PER_MB).toInt()

    private companion object {
        const val BYTES_PER_MB = 1024L * 1024
        const val PERCENT = 100
    }
}

/** Maps `PowerManager.THERMAL_STATUS_*`: none, light, moderate, severe, then critical, emergency and shutdown. */
fun thermalFor(status: Int): ThermalStatus = THERMAL_CODES.getOrElse(status) { ThermalStatus.UNKNOWN }

private val THERMAL_CODES =
    listOf(
        ThermalStatus.NONE,
        ThermalStatus.LIGHT,
        ThermalStatus.MODERATE,
        ThermalStatus.SEVERE,
        ThermalStatus.CRITICAL,
        ThermalStatus.CRITICAL,
        ThermalStatus.CRITICAL,
    )
