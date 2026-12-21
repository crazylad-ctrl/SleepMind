package com.sleepmind.engine

import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.NighttimeInterruption
import com.sleepmind.core.model.PhoneActivityEvent

/**
 * Groups nighttime screen-on/unlock bursts inside a sleep window into discrete interruptions.
 */
class NighttimeInterruptionDetector {
    fun detect(
        windowStartMs: Long,
        windowEndMs: Long,
        events: List<PhoneActivityEvent>,
        calibration: CalibrationProfile = CalibrationProfile()
    ): List<NighttimeInterruption> {
        val marginMs = 10 * 60_000L
        val inside = events
            .filter { it.timestampEpochMs in (windowStartMs + marginMs)..(windowEndMs - marginMs) }
            .sortedBy { it.timestampEpochMs }

        if (inside.isEmpty()) return emptyList()

        // Cluster unlock/active bursts and their closing SCREEN_OFF/LOCKED events into one interruption episode
        val closeTypes = setOf(EventType.SCREEN_OFF, EventType.DEVICE_LOCKED)
        val clusters = mutableListOf<MutableList<PhoneActivityEvent>>()
        for (ev in inside) {
            val lastCluster = clusters.lastOrNull()
            val gapMs = if (lastCluster != null) ev.timestampEpochMs - lastCluster.last().timestampEpochMs else Long.MAX_VALUE
            val closesOpenSession = lastCluster != null &&
                ev.eventType in closeTypes &&
                lastCluster.last().eventType !in closeTypes &&
                gapMs <= 35 * 60_000L
            if (lastCluster == null || (!closesOpenSession && gapMs > 5 * 60_000L)) {
                clusters.add(mutableListOf(ev))
            } else {
                lastCluster.add(ev)
            }
        }

        return clusters.map { cluster ->
            val start = cluster.first().timestampEpochMs
            val end = cluster.last().timestampEpochMs
            val rawDuration = (end - start).coerceAtLeast(
                cluster.maxOfOrNull { it.durationMs } ?: 10_000L
            )
            val unlocks = cluster.count {
                it.eventType == EventType.DEVICE_UNLOCKED || it.eventType == EventType.SCREEN_INTERACTIVE
            }.coerceAtLeast(1)

            val autoClass = when {
                rawDuration <= calibration.shortUnlockThresholdMs && unlocks == 1 ->
                    InterruptionClassification.CHECKING_TIME
                rawDuration >= calibration.minAwakeningDurationMs || unlocks >= 3 ->
                    InterruptionClassification.GENUINE_AWAKENING
                else -> InterruptionClassification.UNCLASSIFIED
            }

            NighttimeInterruption(
                timestampEpochMs = start,
                durationMs = rawDuration,
                unlockCount = unlocks,
                classification = autoClass
            )
        }
    }
}
