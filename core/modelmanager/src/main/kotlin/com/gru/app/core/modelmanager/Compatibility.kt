package com.gru.app.core.modelmanager

import com.gru.app.core.device.TierClassifier
import com.gru.app.core.model.AppError
import com.gru.app.core.model.DeviceProfile
import com.gru.app.core.model.DeviceTier
import com.gru.app.core.model.ModelAsset

/** Free memory wanted beyond the size of the model file. DRAFT until measured on devices (D-010). */
internal const val RAM_HEADROOM_MB = 512

private const val PROVIDER = "litert"
private const val BYTES_PER_MB = 1024L * 1024

/** Null when [asset] may be loaded on a device like [profile]. */
fun compatibilityError(
    asset: ModelAsset,
    profile: DeviceProfile,
): AppError? =
    when {
        PROVIDER !in asset.supportedProviders -> AppError.ModelIncompatible
        TierClassifier().classify(profile).tier == DeviceTier.UNSUPPORTED -> AppError.ModelIncompatible
        profile.totalRamMb < asset.minRamMb -> AppError.ModelIncompatible
        profile.availableRamMb < asset.sizeBytes / BYTES_PER_MB + RAM_HEADROOM_MB -> AppError.OutOfMemory
        else -> null
    }
