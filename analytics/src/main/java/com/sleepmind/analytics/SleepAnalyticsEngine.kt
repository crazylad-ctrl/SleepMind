package com.sleepmind.analytics

import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

data class DailySleepMetrics(
    val dateIso: String,
    val estimatedSleepMinutes: Int,
    val timeInBedMinutes: Int,
    val bedtimeMinuteOfDay: Int,
    val wakeUpMinuteOfDay: Int,
    val interruptionsCount: Int,
    val sleepEfficiencyPercent: Float?,
    val goalAchievementPercent: Int,
    val sleepDebtMinutes: Int,
    val score: TransparentSleepScore
)

data class WeeklySleepMetrics(
    val nightsTracked: Int,
    val avgSleepMinutes: Int,
    val avgBedtimeMinuteOfDay: Int?,
    val avgWakeMinuteOfDay: Int?,
    val mostConsistentDateIso: String?,
    val leastConsistentDateIso: String?,
    val accumulatedSleepDebtMinutes: Int,
    val avgDailyDebtMinutes: Int,
    val weekOverWeekDeltaMinutes: Int?,
    val bedtimeConsistencyStdMin: Int,
    val wakeConsistencyStdMin: Int,
    val debtDisclaimer: String = "Sleep debt is a simplified tracking estimate comparing your configured goal to estimated sleep—not an exact biological measurement."
)

data class MonthlySleepMetrics(
    val nightsTracked: Int,
    val avgSleepMinutes: Int,
    val bedtimeDriftMinutes: Int,
    val wakeDriftMinutes: Int,
    val consistencyScoreOutOf100: Int,
    val goalCompletionRatePercent: Int,
    val behavioralSummary: String
)

data class SmartBedtimeRecommendation(
    val recommendedBedtimeMinuteOfDay: Int,
    val windDownStartMinuteOfDay: Int,
    val rationale: String
)

class SleepAnalyticsEngine(
    private val scoreCalculator: SleepScoreCalculator = SleepScoreCalculator()
) {
    fun computeDaily(
        session: SleepSession,
        history: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailySleepMetrics {
        val target = goal.targetSleepMinutes.coerceAtLeast(240)
        val debt = target - session.estimatedSleepMinutes
        val goalPct = ((session.estimatedSleepMinutes.toDouble() / target) * 100.0).roundToInt()
        val score = scoreCalculator.calculate(session, history, goal, zoneId)
        return DailySleepMetrics(
            dateIso = session.dateIso,
            estimatedSleepMinutes = session.estimatedSleepMinutes,
            timeInBedMinutes = session.timeInBedMinutes,
            bedtimeMinuteOfDay = TimeUtils.minuteOfDay(session.bedtimeEpochMs, zoneId),
            wakeUpMinuteOfDay = TimeUtils.minuteOfDay(session.wakeUpEpochMs, zoneId),
            interruptionsCount = session.interruptions.size,
            sleepEfficiencyPercent = session.sleepEfficiencyPercent,
            goalAchievementPercent = goalPct,
            sleepDebtMinutes = debt,
            score = score
        )
    }

    fun computeWeekly(
        sessionsChronological: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WeeklySleepMetrics {
        val currentWeek = sessionsChronological.takeLast(7)
        if (currentWeek.isEmpty()) {
            return WeeklySleepMetrics(0, 0, null, null, null, null, 0, 0, null, 0, 0)
        }
        val prevWeek = sessionsChronological.dropLast(7).takeLast(7)

        val avgSleep = currentWeek.map { it.estimatedSleepMinutes }.average().roundToInt()
        val bedMins = currentWeek.map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }
        val wakeMins = currentWeek.map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zoneId) }
        val avgBed = TimeUtils.circularMeanMinuteOfDay(bedMins)
        val avgWake = TimeUtils.circularMeanMinuteOfDay(wakeMins)

        val deviations = currentWeek.map { s ->
            val bDev = avgBed?.let { abs(TimeUtils.circularDeltaMinutes(TimeUtils.minuteOfDay(s.bedtimeEpochMs, zoneId), it)) } ?: 0
            val wDev = avgWake?.let { abs(TimeUtils.circularDeltaMinutes(TimeUtils.minuteOfDay(s.wakeUpEpochMs, zoneId), it)) } ?: 0
            s.dateIso to (bDev + wDev)
        }
        val mostConsistent = deviations.minByOrNull { it.second }?.first
        val leastConsistent = deviations.maxByOrNull { it.second }?.first

        val totalDebt = currentWeek.sumOf { (goal.targetSleepMinutes - it.estimatedSleepMinutes).coerceAtLeast(0) }
        val avgDebt = (totalDebt.toDouble() / currentWeek.size).roundToInt()

        val wowDelta = if (prevWeek.isNotEmpty()) {
            avgSleep - prevWeek.map { it.estimatedSleepMinutes }.average().roundToInt()
        } else null

        return WeeklySleepMetrics(
            nightsTracked = currentWeek.size,
            avgSleepMinutes = avgSleep,
            avgBedtimeMinuteOfDay = avgBed,
            avgWakeMinuteOfDay = avgWake,
            mostConsistentDateIso = mostConsistent,
            leastConsistentDateIso = leastConsistent,
            accumulatedSleepDebtMinutes = totalDebt,
            avgDailyDebtMinutes = avgDebt,
            weekOverWeekDeltaMinutes = wowDelta,
            bedtimeConsistencyStdMin = TimeUtils.circularStdDevMinutes(bedMins).roundToInt(),
            wakeConsistencyStdMin = TimeUtils.circularStdDevMinutes(wakeMins).roundToInt()
        )
    }

    fun computeMonthly(
        sessionsChronological: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): MonthlySleepMetrics {
        val month = sessionsChronological.takeLast(30)
        if (month.isEmpty()) {
            return MonthlySleepMetrics(0, 0, 0, 0, 0, 0, "Track at least 3 nights to unlock monthly trend patterns.")
        }
        val avgSleep = month.map { it.estimatedSleepMinutes }.average().roundToInt()
        val half = (month.size / 2).coerceAtLeast(1)
        val firstHalf = month.take(half)
        val secondHalf = month.drop(half).ifEmpty { month }

        val bed1 = TimeUtils.circularMeanMinuteOfDay(firstHalf.map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }) ?: 0
        val bed2 = TimeUtils.circularMeanMinuteOfDay(secondHalf.map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }) ?: 0
        val wake1 = TimeUtils.circularMeanMinuteOfDay(firstHalf.map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zoneId) }) ?: 0
        val wake2 = TimeUtils.circularMeanMinuteOfDay(secondHalf.map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zoneId) }) ?: 0

        val bedDrift = TimeUtils.circularDeltaMinutes(bed2, bed1)
        val wakeDrift = TimeUtils.circularDeltaMinutes(wake2, wake1)

        val std = (TimeUtils.circularStdDevMinutes(month.map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }) +
            TimeUtils.circularStdDevMinutes(month.map { TimeUtils.minuteOfDay(it.wakeUpEpochMs, zoneId) })) / 2.0
        val consistencyScore = (100 - (std * 1.1).roundToInt()).coerceIn(10, 100)

        val goalMetCount = month.count { it.estimatedSleepMinutes >= (goal.targetSleepMinutes * 0.95).roundToInt() }
        val goalRate = ((goalMetCount.toDouble() / month.size) * 100.0).roundToInt()

        val summary = when {
            month.size < 5 -> "Early baseline (${month.size} nights). Keep passive tracking enabled for stronger trend confidence."
            bedDrift >= 25 -> "Bedtime has drifted ${bedDrift}m later across the month; goal met on $goalRate% of nights."
            bedDrift <= -25 -> "Bedtime has shifted ${abs(bedDrift)}m earlier across the month; goal met on $goalRate% of nights."
            else -> "Bedtime has remained relatively stable (${TimeUtils.formatSignedMinutes(bedDrift)} drift); goal met on $goalRate% of nights."
        }

        return MonthlySleepMetrics(
            nightsTracked = month.size,
            avgSleepMinutes = avgSleep,
            bedtimeDriftMinutes = bedDrift,
            wakeDriftMinutes = wakeDrift,
            consistencyScoreOutOf100 = consistencyScore,
            goalCompletionRatePercent = goalRate,
            behavioralSummary = summary
        )
    }

    fun recommendSmartBedtime(
        sessions: List<SleepSession>,
        goal: SleepGoalConfig,
        isWeekend: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SmartBedtimeRecommendation {
        val wakeTarget = if (isWeekend) goal.weekendWakeMinuteOfDay else goal.weekdayWakeMinuteOfDay
        val onsetBuffer = 18
        val idealBed = ((wakeTarget - goal.targetSleepMinutes - onsetBuffer) % 1440 + 1440) % 1440

        val recentBeds = sessions.takeLast(14).map { TimeUtils.minuteOfDay(it.bedtimeEpochMs, zoneId) }
        val avgHistoricalBed = TimeUtils.circularMeanMinuteOfDay(recentBeds)

        val recommended = if (avgHistoricalBed != null) {
            val delta = TimeUtils.circularDeltaMinutes(idealBed, avgHistoricalBed)
            val steppedDelta = delta.coerceIn(-30, 30)
            ((avgHistoricalBed + steppedDelta) % 1440 + 1440) % 1440
        } else {
            idealBed
        }

        val windDown = ((recommended - goal.windDownMinutesBeforeBed) % 1440 + 1440) % 1440
        val rationale = if (avgHistoricalBed != null) {
            "Tailored from your ${TimeUtils.formatDuration(goal.targetSleepMinutes)} goal, " +
                "${TimeUtils.formatMinuteOfDay(wakeTarget)} wake target, and recent ${TimeUtils.formatMinuteOfDay(avgHistoricalBed)} average bedtime."
        } else {
            "Calculated from your ${TimeUtils.formatDuration(goal.targetSleepMinutes)} goal plus 18m onset buffer before ${TimeUtils.formatMinuteOfDay(wakeTarget)}."
        }
        return SmartBedtimeRecommendation(recommended, windDown, rationale)
    }
}
