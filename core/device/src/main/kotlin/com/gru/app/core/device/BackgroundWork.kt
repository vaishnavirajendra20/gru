package com.gru.app.core.device

/** DRAFT until heat and battery are measured on devices (D-010). */
private const val LOW_BATTERY_PERCENT = 15

/** Hot enough that Android is slowing the device down noticeably. */
fun isHot(thermal: ThermalStatus) = thermal == ThermalStatus.SEVERE || thermal == ThermalStatus.CRITICAL

/**
 * Whether work nobody is waiting for should stop for now (plan T3.5.3): always when the device is hot, and on low
 * battery or power saving unless it is charging.
 */
fun postponeBackgroundWork(
    thermal: ThermalStatus,
    batteryPercent: Int?,
    charging: Boolean,
    powerSave: Boolean,
): Boolean =
    isHot(thermal) ||
        (!charging && (powerSave || (batteryPercent ?: PERCENT) <= LOW_BATTERY_PERCENT))

private const val PERCENT = 100
