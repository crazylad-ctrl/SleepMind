package com.sleepmind.tracking

import android.content.Context
import android.os.Build
import android.os.PowerManager

/**
 * Local only background reliability diagnostics and stale task deadline guard,
 * adapted from brewkits/kmpworkmanager (Apache-2.0) with zero cloud telemetry.
 */
data class BackgroundReliabilitySnapshot(
    val inDozeMode: Boolean,
    val powerSaveEnabled: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val needsBatteryWhitelistGuidance: Boolean
)

data class LocalTaskTelemetryEvent(
    val taskName: String,
    val status: String,
    val durationMs: Long,
    val timestampEpochMs: Long,
    val detail: String = ""
)

object BackgroundHealthDiagnostics {

    fun captureSnapshot(context: Context): BackgroundReliabilitySnapshot {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val inDoze = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) pm?.isDeviceIdleMode == true else false
        val powerSave = pm?.isPowerSaveMode == true
        val ignoringOpt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else true
        return BackgroundReliabilitySnapshot(
            inDozeMode = inDoze,
            powerSaveEnabled = powerSave,
            ignoringBatteryOptimizations = ignoringOpt,
            needsBatteryWhitelistGuidance = !ignoringOpt
        )
    }

    /**
     * Stale task deadline guard (kmpworkmanager ExecutionStatus.SKIPPED pattern).
     */
    fun isPastDeadline(deadlineEpochMs: Long, nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        return deadlineEpochMs > 0L && nowEpochMs > deadlineEpochMs
    }
}
