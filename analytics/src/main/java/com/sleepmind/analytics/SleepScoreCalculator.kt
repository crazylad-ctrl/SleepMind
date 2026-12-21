package com.sleepmind.analytics

import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

data class ScoreFactor(
    val name: String,
    val earnedPoints: Int,
    val maxPoints: Int,
    val explanation: String
)

data class TransparentSleepScore(
    val totalScore: Int,
    val factors: List<ScoreFactor>,
    val disclaimer: String = "SleepMind Score is a transparent habit-tracking estimate based on your schedule and phone activity—not a clinically validated medical score."
)

class SleepScoreCalculator {

    fun calculate(
        session: SleepSession,
        recentHistory: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TransparentSleepScore {
        val targetMin = goal.targetSleepMinutes.coerceAtLeast(240)

        val durationRatio = session.estimatedSleepMinutes.toDouble() / targetMin.toDouble()
        val durationPts = when {
            durationRatio in 0.95..1.15 -> 30
            durationRatio in 0.85..1.25 -> 24
            durationRatio in 0.75..1.35 -> 17
            durationRatio >= 0.60 -> 10
            else -> 4
        }

        val window = (recentHistory.takeLast(6) + session).distinctBy { it.dateIso }
        val bedMinutes = window.map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }
        val wakeMinutes = window.map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zoneId) }
        val avgStdDev = (TimeUtils.circularStdDevMinutes(bedMinutes) + TimeUtils.circularStdDevMinutes(wakeMinutes)) / 2.0
        val consistencyPts = when {
            window.size < 2 -> 14
            avgStdDev <= 20.0 -> 20
            avgStdDev <= 35.0 -> 16
            avgStdDev <= 55.0 -> 11
            avgStdDev <= 80.0 -> 6
            else -> 2
        }

        val bedDelta = abs(
            TimeUtils.circularDeltaMinutes(
                TimeUtils.minuteOfDay(session.bedtimeEpochMs, zoneId),
                goal.weekdayBedtimeMinuteOfDay
            )
        )
        val bedPts = when {
            bedDelta <= 20 -> 15
            bedDelta <= 45 -> 12
            bedDelta <= 75 -> 8
            bedDelta <= 120 -> 4
            else -> 1
        }

        val wakeDelta = abs(
            TimeUtils.circularDeltaMinutes(
                TimeUtils.minuteOfDay(session.wakeUpEpochMs, zoneId),
                goal.weekdayWakeMinuteOfDay
            )
        )
        val wakePts = when {
            wakeDelta <= 20 -> 15
            wakeDelta <= 45 -> 12
            wakeDelta <= 75 -> 8
            wakeDelta <= 120 -> 4
            else -> 1
        }

        val meaningfulInterruptions = session.interruptions.count {
            it.classification != InterruptionClassification.ACCIDENTAL_UNLOCK
        }
        val interruptionPts = when (meaningfulInterruptions) {
            0 -> 10
            1 -> 8
            2 -> 5
            3 -> 3
            else -> 1
        }

        val goalPct = ((session.estimatedSleepMinutes.toDouble() / targetMin) * 100.0).roundToInt()
        val goalPts = when {
            goalPct >= 100 -> 10
            goalPct >= 90 -> 8
            goalPct >= 80 -> 5
            goalPct >= 70 -> 3
            else -> 1
        }

        val factors = listOf(
            ScoreFactor(
                name = "Sleep Duration",
                earnedPoints = durationPts,
                maxPoints = 30,
                explanation = "${TimeUtils.formatDuration(session.estimatedSleepMinutes)} vs ${TimeUtils.formatDuration(targetMin)} target ($goalPct%)."
            ),
            ScoreFactor(
                name = "Schedule Consistency",
                earnedPoints = consistencyPts,
                maxPoints = 20,
                explanation = if (window.size < 2) "Building baseline (need 2+ nights)." else "Recent timing variation ±${avgStdDev.roundToInt()} min."
            ),
            ScoreFactor(
                name = "Bedtime Regularity",
                earnedPoints = bedPts,
                maxPoints = 15,
                explanation = "${bedDelta}m from your ${TimeUtils.formatMinuteOfDay(goal.weekdayBedtimeMinuteOfDay)} target."
            ),
            ScoreFactor(
                name = "Wake-Up Regularity",
                earnedPoints = wakePts,
                maxPoints = 15,
                explanation = "${wakeDelta}m from your ${TimeUtils.formatMinuteOfDay(goal.weekdayWakeMinuteOfDay)} target."
            ),
            ScoreFactor(
                name = "Nighttime Continuity",
                earnedPoints = interruptionPts,
                maxPoints = 10,
                explanation = "$meaningfulInterruptions meaningful nighttime phone interruption(s)."
            ),
            ScoreFactor(
                name = "Goal Achievement",
                earnedPoints = goalPts,
                maxPoints = 10,
                explanation = "Reached $goalPct% of your configured sleep goal."
            )
        )

        return TransparentSleepScore(
            totalScore = factors.sumOf { it.earnedPoints }.coerceIn(0, 100),
            factors = factors
        )
    }
}
