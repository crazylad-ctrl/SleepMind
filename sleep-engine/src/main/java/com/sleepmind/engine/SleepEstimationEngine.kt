package com.sleepmind.engine

import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.NighttimeInterruption
import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import com.sleepmind.core.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Modular, explainable, rule-based sleep estimation engine.
 * Independent from Android UI and Health Connect SDK classes.
 *
 * Never fabricates REM/deep/light stages from phone inactivity alone.
 */
class SleepEstimationEngine(
    private val interruptionDetector: NighttimeInterruptionDetector = NighttimeInterruptionDetector(),
    private val reconciler: HealthConnectReconciler = HealthConnectReconciler()
) {
    data class EstimationInput(
        val wakeDate: LocalDate,
        val zoneId: ZoneId,
        val events: List<PhoneActivityEvent>,
        val historicalSessions: List<SleepSession> = emptyList(),
        val healthConnectCandidates: List<SleepSession> = emptyList(),
        val calibration: CalibrationProfile = CalibrationProfile(),
        val goal: SleepGoalConfig = SleepGoalConfig()
    )

    data class EstimationResult(
        val session: SleepSession?,
        val rejectedReason: String? = null
    )

    fun estimateForWakeDate(input: EstimationInput): EstimationResult {
        val zone = input.zoneId
        // Nocturnal search window: 19:00 previous evening -> 14:00 on wakeDate
        val windowStart = ZonedDateTime.of(input.wakeDate.minusDays(1), LocalTime.of(19, 0), zone)
            .toInstant().toEpochMilli()
        val windowEnd = ZonedDateTime.of(input.wakeDate, LocalTime.of(14, 0), zone)
            .toInstant().toEpochMilli()

        val sortedEvents = input.events
            .filter { it.timestampEpochMs in (windowStart - 3 * 3_600_000L)..(windowEnd + 2 * 3_600_000L) }
            .sortedBy { it.timestampEpochMs }

        val hcForNight = input.healthConnectCandidates.filter { candidate ->
            val wakeLocal = Instant.ofEpochMilli(candidate.wakeUpEpochMs).atZone(zone).toLocalDate()
            wakeLocal == input.wakeDate
        }

        val passiveEstimate = estimatePassiveOnly(
            wakeDate = input.wakeDate,
            zone = zone,
            windowStart = windowStart,
            windowEnd = windowEnd,
            sortedEvents = sortedEvents,
            historicalSessions = input.historicalSessions,
            calibration = input.calibration,
            goal = input.goal
        )

        // If Health Connect has a wearable or external session for this night, reconcile transparently
        if (hcForNight.isNotEmpty()) {
            val reconciled = reconciler.reconcile(
                passiveEstimate = passiveEstimate,
                healthConnectSessions = hcForNight
            )
            return EstimationResult(session = reconciled)
        }

        if (passiveEstimate == null) {
            return EstimationResult(
                session = null,
                rejectedReason = if (sortedEvents.isEmpty()) {
                    "Insufficient phone activity history for ${input.wakeDate}."
                } else {
                    "No nocturnal inactivity window meeting sleep duration and timing criteria was found."
                }
            )
        }

        return EstimationResult(session = passiveEstimate)
    }

    private fun estimatePassiveOnly(
        wakeDate: LocalDate,
        zone: ZoneId,
        windowStart: Long,
        windowEnd: Long,
        sortedEvents: List<PhoneActivityEvent>,
        historicalSessions: List<SleepSession>,
        calibration: CalibrationProfile,
        goal: SleepGoalConfig
    ): SleepSession? {
        if (sortedEvents.size < 2) return null

        val priorBedtimeMin = computeHistoricalPriorBedtime(historicalSessions, goal, zone)
        val priorWakeMin = computeHistoricalPriorWake(historicalSessions, goal, zone)

        // Identify meaningful interaction boundaries (screen off / lock -> next unlock / interactive)
        val interactionEvents = sortedEvents.filter {
            it.eventType in setOf(
                EventType.SCREEN_OFF,
                EventType.SCREEN_ON,
                EventType.DEVICE_UNLOCKED,
                EventType.DEVICE_LOCKED,
                EventType.SCREEN_INTERACTIVE,
                EventType.APP_FOREGROUND
            )
        }
        if (interactionEvents.size < 2) return null

        // Build inactivity intervals between consecutive interaction events
        data class Gap(val startMs: Long, val endMs: Long, val startType: EventType, val endType: EventType) {
            val durationMs: Long get() = endMs - startMs
        }

        val idleStartTypes = setOf(EventType.SCREEN_OFF, EventType.DEVICE_LOCKED)
        val wakeEventTypes = setOf(
            EventType.SCREEN_ON,
            EventType.DEVICE_UNLOCKED,
            EventType.SCREEN_INTERACTIVE,
            EventType.APP_FOREGROUND
        )
        val rawGaps = mutableListOf<Gap>()
        for (i in 0 until interactionEvents.size - 1) {
            val curr = interactionEvents[i]
            val next = interactionEvents[i + 1]
            if (curr.eventType in idleStartTypes && next.eventType in wakeEventTypes) {
                val delta = next.timestampEpochMs - curr.timestampEpochMs
                if (delta >= 20 * 60_000L) {
                    rawGaps.add(Gap(curr.timestampEpochMs, next.timestampEpochMs, curr.eventType, next.eventType))
                }
            }
        }
        if (rawGaps.isEmpty()) return null

        // Merge nocturnal gaps separated only by brief interruptions (<= 25 min active bursts)
        data class CandidateWindow(
            val startMs: Long,
            val endMs: Long,
            val internalEventTimestamps: List<PhoneActivityEvent>
        ) {
            val totalSpanMs: Long get() = endMs - startMs
        }

        val candidates = mutableListOf<CandidateWindow>()
        var idx = 0
        while (idx < rawGaps.size) {
            var startMs = rawGaps[idx].startMs
            var endMs = rawGaps[idx].endMs
            var j = idx + 1
            while (j < rawGaps.size) {
                val bridgeDurationMs = rawGaps[j].startMs - endMs
                val nextGapMs = rawGaps[j].durationMs
                // Merge across nighttime phone checks up to 35 min if followed by >= 45 min of sleep
                if (bridgeDurationMs in 0..(35 * 60_000L) && nextGapMs >= 45 * 60_000L) {
                    endMs = rawGaps[j].endMs
                    j++
                } else {
                    break
                }
            }
            val internal = interactionEvents.filter { it.timestampEpochMs in (startMs + 1)..(endMs - 1) }
            candidates.add(CandidateWindow(startMs, endMs, internal))
            idx = j
        }

        // Score candidates: must overlap nocturnal hours, have >= 2.5h span, and reject pure daytime inactivity
        val scored = candidates.mapNotNull { cand ->
            val spanMinutes = (cand.totalSpanMs / 60_000L).toInt()
            if (spanMinutes < 150 || spanMinutes > 15 * 60) return@mapNotNull null

            val startLocal = Instant.ofEpochMilli(cand.startMs).atZone(zone)
            val endLocal = Instant.ofEpochMilli(cand.endMs).atZone(zone)

            // Reject pure daytime inactivity (e.g., phone left untouched 09:30 to 16:30)
            val isPureDaytime = startLocal.hour in 8..18 && endLocal.hour in 10..20 &&
                startLocal.toLocalDate() == endLocal.toLocalDate()
            if (isPureDaytime) return@mapNotNull null

            // Must end on wakeDate (between 02:30 and 14:30)
            if (endLocal.toLocalDate() != wakeDate) return@mapNotNull null
            if (endLocal.hour < 2 || endLocal.hour > 14) return@mapNotNull null

            val bedMin = startLocal.hour * 60 + startLocal.minute
            val wakeMin = endLocal.hour * 60 + endLocal.minute
            val bedDelta = abs(TimeUtils.circularDeltaMinutes(bedMin, priorBedtimeMin))
            val wakeDelta = abs(TimeUtils.circularDeltaMinutes(wakeMin, priorWakeMin))

            // Prefer longer nocturnal span aligned with prior schedule
            val durationScore = min(spanMinutes, 540) * 0.15
            val alignmentPenalty = (bedDelta * 0.08) + (wakeDelta * 0.08)
            val score = durationScore - alignmentPenalty
            cand to score
        }

        val best = scored.maxByOrNull { it.second }?.first ?: return null

        val lastNightInteractionMs = best.startMs
        val firstMorningInteractionMs = best.endMs

        // Detect nighttime interruptions inside the candidate window
        val interruptions = interruptionDetector.detect(
            windowStartMs = lastNightInteractionMs,
            windowEndMs = firstMorningInteractionMs,
            events = best.internalEventTimestamps,
            calibration = calibration
        )

        // Apply calibrated onset latency & user correction biases
        val onsetLatencyMin = calibration.estimatedSleepOnsetLatencyMinutes.coerceIn(5, 45)
        val bedtimeMs = lastNightInteractionMs + (calibration.bedtimeBiasMinutes * 60_000L)
        val sleepOnsetMs = bedtimeMs + (onsetLatencyMin * 60_000L)
        val wakeUpMs = firstMorningInteractionMs + (calibration.wakeBiasMinutes * 60_000L)

        val safeWakeMs = max(wakeUpMs, sleepOnsetMs + 30 * 60_000L)
        val timeInBedMinutes = ((safeWakeMs - bedtimeMs) / 60_000L).toInt().coerceAtLeast(30)

        // Subtract awake duration from genuine/unclassified interruptions (not accidental 5s checks)
        val awakeDeductionMinutes = interruptions
            .filter { it.classification != InterruptionClassification.ACCIDENTAL_UNLOCK }
            .sumOf { interruption ->
                if (interruption.durationMs >= calibration.minAwakeningDurationMs) {
                    (interruption.durationMs / 60_000L).toInt().coerceAtLeast(2)
                } else {
                    // Brief time-check adds minimal wake penalty
                    1
                }
            }

        val estimatedSleepMinutes = (timeInBedMinutes - onsetLatencyMin - awakeDeductionMinutes)
            .coerceAtLeast(30)
            .coerceAtMost(timeInBedMinutes)

        // Detect timezone shifts across events
        val distinctTimezones = sortedEvents.map { it.timezoneId }.distinct()
        val timezoneChanged = distinctTimezones.size > 1

        // Build transparent confidence score & supporting evidence
        var confidence = 78
        val evidence = mutableListOf<String>()
        val alternatives = mutableListOf<String>()

        evidence.add(
            "Last phone activity at ${TimeUtils.formatClockTime(lastNightInteractionMs, zone)}; " +
                "first morning interaction at ${TimeUtils.formatClockTime(firstMorningInteractionMs, zone)}."
        )
        evidence.add(
            "Continuous nocturnal inactivity window of ${TimeUtils.formatDuration(timeInBedMinutes)} " +
                "with ${onsetLatencyMin}m estimated sleep onset latency."
        )

        val bedDeltaFromPrior = abs(TimeUtils.circularDeltaMinutes(TimeUtils.minuteOfDay(bedtimeMs, zone), priorBedtimeMin))
        val wakeDeltaFromPrior = abs(TimeUtils.circularDeltaMinutes(TimeUtils.minuteOfDay(safeWakeMs, zone), priorWakeMin))

        if (bedDeltaFromPrior <= 45) {
            confidence += 7
            evidence.add("Bedtime aligns within ${bedDeltaFromPrior}m of your recent sleep pattern.")
        } else if (bedDeltaFromPrior > 120) {
            confidence -= 12
            alternatives.add("Phone went idle ${bedDeltaFromPrior}m away from your usual bedtime; you may have been reading, studying, or watching TV.")
        }

        if (wakeDeltaFromPrior <= 45) {
            confidence += 6
            evidence.add("Morning unlock aligns within ${wakeDeltaFromPrior}m of your usual wake time.")
        } else if (wakeDeltaFromPrior > 120) {
            confidence -= 10
            alternatives.add("First phone unlock occurred ${wakeDeltaFromPrior}m from your typical wake-up; you may have woken earlier without checking your phone.")
        }

        if (interruptions.isNotEmpty()) {
            evidence.add("Detected ${interruptions.size} nighttime phone interruption(s) during the sleep window.")
            if (interruptions.size >= 4) {
                confidence -= 10
                alternatives.add("Frequent nighttime unlocks suggest fragmented sleep or staying awake on your phone.")
            }
        }

        // Check charging signal near bedtime (boosts confidence modestly)
        val pluggedNearBed = sortedEvents.any {
            it.eventType == EventType.POWER_CONNECTED &&
                abs(it.timestampEpochMs - lastNightInteractionMs) <= 30 * 60_000L
        }
        if (pluggedNearBed) {
            confidence += 5
            evidence.add("Device was connected to charger near bedtime.")
        }

        if (timezoneChanged) {
            confidence -= 8
            evidence.add("Timezone transition detected (${distinctTimezones.joinToString(" → ")}); timestamps normalized to ${zone.id}.")
            alternatives.add("Travel and timezone changes can temporarily shift phone usage relative to actual sleep.")
        }

        if (sortedEvents.size < 4) {
            confidence -= 15
            alternatives.add("Sparse event log for this night reduces boundary precision.")
        }

        // Always include honest passive-tracking caveat
        alternatives.add("Passive screen inactivity cannot prove biological sleep (e.g., phone left in another room or using another device).")

        confidence = confidence.coerceIn(25, 92) // Passive phone tracking never claims 100% certainty
        val confidenceLevel = when {
            confidence >= 75 -> ConfidenceLevel.HIGH
            confidence >= 55 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
        val uncertaintyMinutes = when (confidenceLevel) {
            ConfidenceLevel.HIGH -> 15
            ConfidenceLevel.MEDIUM -> 25
            ConfidenceLevel.LOW -> 40
        }

        return SleepSession(
            dateIso = wakeDate.toString(),
            bedtimeEpochMs = bedtimeMs,
            estimatedSleepOnsetEpochMs = sleepOnsetMs,
            wakeUpEpochMs = safeWakeMs,
            lastNightInteractionEpochMs = lastNightInteractionMs,
            firstMorningInteractionEpochMs = firstMorningInteractionMs,
            timeInBedMinutes = timeInBedMinutes,
            estimatedSleepMinutes = estimatedSleepMinutes,
            confidenceScore = confidence,
            confidenceLevel = confidenceLevel,
            uncertaintyMinutes = uncertaintyMinutes,
            supportingEvidence = evidence,
            alternativeExplanations = alternatives,
            source = SleepSource.SLEEPMIND_ESTIMATED,
            sourceAppPackage = "com.sleepmind.app",
            timezoneId = zone.id,
            interruptions = interruptions,
            stages = emptyList() // Never fabricate sleep stages from phone inactivity
        )
    }

    private fun computeHistoricalPriorBedtime(
        history: List<SleepSession>,
        goal: SleepGoalConfig,
        zone: ZoneId
    ): Int {
        val recent = history.takeLast(14).map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zone) }
        return TimeUtils.circularMeanMinuteOfDay(recent) ?: goal.weekdayBedtimeMinuteOfDay
    }

    private fun computeHistoricalPriorWake(
        history: List<SleepSession>,
        goal: SleepGoalConfig,
        zone: ZoneId
    ): Int {
        val recent = history.takeLast(14).map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zone) }
        return TimeUtils.circularMeanMinuteOfDay(recent) ?: goal.weekdayWakeMinuteOfDay
    }
}
