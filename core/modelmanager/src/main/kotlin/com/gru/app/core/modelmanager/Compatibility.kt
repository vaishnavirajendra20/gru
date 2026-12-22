package com.gru.app.core.modelmanager

import com.gru.app.core.device.TierClassifier
import com.gru.app.core.model.AppError
import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.DeviceTier
import com.gru.app.core.model.ModelAsset

/** Free memory wanted beyond the size of the model file. DRAFT until measured on devices (D-010). */
internal const val RAM_HEADROOM_MB = 512

private val RUNTIMES = setOf("litert", "onnx")
private const val BYTES_PER_MB = 1024L * 1024

/** How a model suits a device. The memory cases are warnings the student may override; the last is not. */
enum class Fit { GOOD, LOW_MEMORY_NOW, TOO_LITTLE_MEMORY, UNSUPPORTED }

fun fitOf(
    asset: ModelAsset,
    profile: DeviceProfile,
): Fit =
    when {
        asset.supportedProviders.none { it in RUNTIMES } -> Fit.UNSUPPORTED
        TierClassifier().classify(profile).tier == DeviceTier.UNSUPPORTED -> Fit.UNSUPPORTED
        profile.totalRamMb < asset.minRamMb -> Fit.TOO_LITTLE_MEMORY
        profile.availableRamMb < asset.sizeBytes / BYTES_PER_MB + RAM_HEADROOM_MB -> Fit.LOW_MEMORY_NOW
        else -> Fit.GOOD
    }

/** Null when [asset] may be loaded on a device like [profile]. */
fun compatibilityError(
    asset: ModelAsset,
    profile: DeviceProfile,
    override: Boolean = false,
): AppError? {
    val fit = fitOf(asset, profile)
    return when {
        fit == Fit.UNSUPPORTED -> AppError.ModelIncompatible
        override || fit == Fit.GOOD -> null
        fit == Fit.TOO_LITTLE_MEMORY -> AppError.ModelIncompatible
        else -> AppError.OutOfMemory
    }
}
