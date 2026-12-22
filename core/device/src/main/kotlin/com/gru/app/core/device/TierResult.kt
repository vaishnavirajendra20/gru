package com.gru.app.core.device

import com.gru.app.core.model.DeviceTier

/** Result of classification, with the reasons so the UI can explain a reduced or disabled feature. */
data class TierResult(
    val tier: DeviceTier,
    val provisional: Boolean,
    val reasons: List<String>,
)
