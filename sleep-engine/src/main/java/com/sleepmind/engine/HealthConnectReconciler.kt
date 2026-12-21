package com.sleepmind.engine

import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Reconciles passive SleepMind estimates against Health Connect sessions from wearables or other apps.
 * Priority: USER_CORRECTION > HEALTH_CONNECT_WEARABLE > HEALTH_CONNECT_APP > SLEEPMIND_ESTIMATED.
 */
class HealthConnectReconciler {
    fun reconcile(
        passiveEstimate: SleepSession?,
        healthConnectSessions: List<SleepSession>
    ): SleepSession? {
        if (healthConnectSessions.isEmpty()) return passiveEstimate

        val primaryHc = healthConnectSessions.maxByOrNull { session ->
            val priority = when (session.source) {
                SleepSource.HEALTH_CONNECT_WEARABLE -> 3
                SleepSource.HEALTH_CONNECT_APP -> 2
                else -> 1
            }
            priority * 10_000 + session.estimatedSleepMinutes
        } ?: return passiveEstimate

        if (passiveEstimate == null) return primaryHc

        val overlapRatio = computeOverlapRatio(
            passiveEstimate.bedtimeEpochMs,
            passiveEstimate.wakeUpEpochMs,
            primaryHc.bedtimeEpochMs,
            primaryHc.wakeUpEpochMs
        )
        val durationDiffMin = abs(primaryHc.estimatedSleepMinutes - passiveEstimate.estimatedSleepMinutes)
        val conflictSummary = if (overlapRatio < 0.5f || durationDiffMin >= 45) {
            "Reconciled with ${primaryHc.source.name}: Health Connect recorded ${primaryHc.estimatedSleepMinutes}m " +
                "vs SleepMind phone estimate ${passiveEstimate.estimatedSleepMinutes}m (${durationDiffMin}m difference). " +
                "Prioritized external sensor data while keeping phone interruption context."
        } else {
            "Confirmed by ${primaryHc.source.name} (overlap ${(overlapRatio * 100).toInt()}%)."
        }

        val combinedEvidence = (primaryHc.supportingEvidence + passiveEstimate.supportingEvidence + conflictSummary)
            .distinct()

        return primaryHc.copy(
            interruptions = passiveEstimate.interruptions,
            lastNightInteractionEpochMs = passiveEstimate.lastNightInteractionEpochMs,
            firstMorningInteractionEpochMs = passiveEstimate.firstMorningInteractionEpochMs,
            supportingEvidence = combinedEvidence,
            conflictNote = conflictSummary
        )
    }

    fun computeOverlapRatio(startA: Long, endA: Long, startB: Long, endB: Long): Float {
        val overlap = (min(endA, endB) - max(startA, startB)).coerceAtLeast(0L)
        val union = (max(endA, endB) - min(startA, startB)).coerceAtLeast(1L)
        return overlap.toFloat() / union.toFloat()
    }
}
