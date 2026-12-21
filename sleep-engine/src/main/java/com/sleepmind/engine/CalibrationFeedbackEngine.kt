package com.sleepmind.engine

import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import kotlin.math.roundToInt

/**
 * Learns from manual sleep corrections and interruption classifications using bounded EMA updates.
 */
class CalibrationFeedbackEngine {
    fun applyManualCorrection(
        original: SleepSession,
        correctedBedtimeMs: Long,
        correctedWakeUpMs: Long,
        profile: CalibrationProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Pair<SleepSession, CalibrationProfile> {
        val bedDiffMin = ((correctedBedtimeMs - original.bedtimeEpochMs) / 60_000L).toInt().coerceIn(-90, 90)
        val wakeDiffMin = ((correctedWakeUpMs - original.wakeUpEpochMs) / 60_000L).toInt().coerceIn(-90, 90)

        val alpha = 0.25
        val updatedBedBias = (profile.bedtimeBiasMinutes * (1 - alpha) + (profile.bedtimeBiasMinutes + bedDiffMin) * alpha)
            .roundToInt().coerceIn(-45, 45)
        val updatedWakeBias = (profile.wakeBiasMinutes * (1 - alpha) + (profile.wakeBiasMinutes + wakeDiffMin) * alpha)
            .roundToInt().coerceIn(-45, 45)

        val newProfile = profile.copy(
            bedtimeBiasMinutes = updatedBedBias,
            wakeBiasMinutes = updatedWakeBias,
            correctionCount = profile.correctionCount + 1,
            lastUpdatedEpochMs = nowEpochMs
        )

        val newTimeInBed = ((correctedWakeUpMs - correctedBedtimeMs) / 60_000L).toInt().coerceAtLeast(15)
        val onsetLatency = profile.estimatedSleepOnsetLatencyMinutes.coerceIn(5, 30)
        val newSleepMin = (newTimeInBed - onsetLatency).coerceAtLeast(15)

        val updatedSession = original.copy(
            bedtimeEpochMs = correctedBedtimeMs,
            estimatedSleepOnsetEpochMs = correctedBedtimeMs + onsetLatency * 60_000L,
            wakeUpEpochMs = correctedWakeUpMs,
            timeInBedMinutes = newTimeInBed,
            estimatedSleepMinutes = newSleepMin,
            confidenceScore = 95,
            isUserCorrected = true,
            source = SleepSource.MANUAL_CORRECTION,
            supportingEvidence = original.supportingEvidence + "Manually verified and adjusted by you."
        )

        return updatedSession to newProfile
    }

    fun applyInterruptionClassification(
        classification: InterruptionClassification,
        durationMs: Long,
        profile: CalibrationProfile,
        nowEpochMs: Long = System.currentTimeMillis()
    ): CalibrationProfile {
        return when (classification) {
            InterruptionClassification.ACCIDENTAL_UNLOCK,
            InterruptionClassification.CHECKING_TIME -> {
                val updatedShort = ((profile.shortUnlockThresholdMs * 0.8) + (durationMs * 0.2))
                    .toLong().coerceIn(10_000L, 60_000L)
                profile.copy(
                    shortUnlockThresholdMs = updatedShort,
                    accidentalUnlockCount = profile.accidentalUnlockCount + 1,
                    lastUpdatedEpochMs = nowEpochMs
                )
            }
            InterruptionClassification.GENUINE_AWAKENING -> {
                val updatedMinAwake = ((profile.minAwakeningDurationMs * 0.85) + (durationMs * 0.15))
                    .toLong().coerceIn(30_000L, 180_000L)
                profile.copy(
                    minAwakeningDurationMs = updatedMinAwake,
                    genuineAwakeningCount = profile.genuineAwakeningCount + 1,
                    lastUpdatedEpochMs = nowEpochMs
                )
            }
            else -> profile
        }
    }
}
