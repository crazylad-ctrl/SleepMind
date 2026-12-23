package com.sleepmind.analytics

import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Local only sleep need calculator, deterministic offline sleep coach Q&A,
 * rotating shift presets, vacation alarm pause guard, and habit streak tracker.
 * Inspired by 0xCodez/pulsr (MIT), SysAdminDoc/AlarmClockXtreme (Apache-2.0),
 * and clean room habit mechanics.
 */
object LocalSleepCoachAndNeedEngine {

    data class TonightSleepNeed(
        val baseGoalMin: Int,
        val strainExtraMin: Int,
        val debtCarryoverMin: Int,
        val totalNeedMin: Int,
        val recommendedBedtimeMinFromNoon: Int
    )

    enum class ShiftCyclePreset(val label: String, val pattern: String) {
        STANDARD_WEEKDAY("Standard Mon to Fri", "WWWWWOO"),
        FOUR_ON_FOUR_OFF("4 On 4 Off", "WWWWOOOO"),
        DDNNO("DDNNO Rotation", "DDNNO"),
        PITMAN("Pitman 2 2 3", "WWOOOWW")
    }

    data class HabitStreakSummary(
        val currentStreakDays: Int,
        val bestStreakDays: Int,
        val strengthPct: Int
    )

    /**
     * Computes tonight's dynamic sleep need from base goal, daily strain (0..21 scale),
     * and rolling sleep debt carryover (capped at +60m per night for sustainable recovery).
     */
    fun computeTonightSleepNeed(
        baseGoalMin: Int,
        dailyStrainScore: Double,
        rollingDebtMin: Int,
        targetWakeMinFromNoon: Int
    ): TonightSleepNeed {
        val strainExtra = (dailyStrainScore.coerceIn(0.0, 21.0) * 2.4).roundToInt()
        val debtCarry = (rollingDebtMin.coerceAtLeast(0) * 0.25).roundToInt().coerceAtMost(60)
        val total = (baseGoalMin + strainExtra + debtCarry).coerceIn(390, 630)
        val recBed = targetWakeMinFromNoon - total
        return TonightSleepNeed(baseGoalMin, strainExtra, debtCarry, total, recBed)
    }

    /**
     * Checks whether a repeating alarm is paused for vacation until resumeDateIso (inclusive).
     */
    fun isAlarmPausedForVacation(todayIso: String, resumeDateIso: String?): Boolean {
        if (resumeDateIso.isNullOrBlank()) return false
        return runCatching {
            val today = LocalDate.parse(todayIso)
            val resume = LocalDate.parse(resumeDateIso)
            today.isBefore(resume)
        }.getOrDefault(false)
    }

    /**
     * Computes current streak, best streak, and forgiving EMA strength while allowing
     * excused skip days ("S") without breaking the streak chain.
     * Input codes per day: 'Y' (completed), 'S' (excused skip), 'N' (missed).
     */
    fun computeHabitStreakWithSkips(dayCodes: List<Char>, alpha: Double = 0.15): HabitStreakSummary {
        var cur = 0
        var best = 0
        var ema = 50.0
        for (c in dayCodes) {
            when (c) {
                'Y' -> {
                    cur++
                    if (cur > best) best = cur
                    ema = ema * (1.0 - alpha) + 100.0 * alpha
                }
                'S' -> {
                    // Excused skip preserves current streak and EMA without inflating either
                }
                else -> {
                    cur = 0
                    ema = ema * (1.0 - alpha)
                }
            }
        }
        return HabitStreakSummary(cur, best, ema.roundToInt().coerceIn(0, 100))
    }

    /**
     * 100% deterministic offline sleep coach Q&A grounded in the user's local nights.
     * Zero API keys, zero network calls.
     */
    fun answerOfflineQuestion(
        question: String,
        nights: List<CircadianAndRegularityEngine.NightWindow>,
        baseGoalMin: Int = 468
    ): String {
        val q = question.lowercase()
        val avgTst = if (nights.isEmpty()) baseGoalMin else nights.map { it.tstMin }.average().roundToInt()
        val sri = CircadianAndRegularityEngine.computeSri(nights)
        val mctq = CircadianAndRegularityEngine.computeMctq(nights)
        val ext = CircadianAndRegularityEngine.computeExtendedMctq(nights)
        val debt = nights.takeLast(7).sumOf { (baseGoalMin - it.tstMin).coerceAtLeast(0) }

        return when {
            "bedtime" in q || "tonight" in q || "when" in q -> {
                val need = computeTonightSleepNeed(baseGoalMin, 10.0, debt, 1155)
                "With ${debt}m of recent sleep debt, tonight's target is ${need.totalNeedMin / 60}h ${need.totalNeedMin % 60}m. Aim to start winding down 30 minutes before your recommended bedtime."
            }
            "jetlag" in q || "weekend" in q || "regular" in q -> {
                "Your Sleep Regularity Index is ${"%.1f".format(sri)}/100 and signed social jetlag is ${ext.signedSjlRelMin.roundToInt()} min (${mctq.chronotypeLabel}). Keeping weekend wake within 45 minutes of weekdays steadies your clock."
            }
            "caffeine" in q || "coffee" in q -> {
                "Caffeine decays with an average 5 hour half life. Cutting off caffeine at least 8 to 10 hours before bedtime keeps residual levels under 40 mg."
            }
            else -> {
                "Over ${nights.size} logged nights you averaged ${avgTst / 60}h ${avgTst % 60}m with an SRI of ${"%.1f".format(sri)}/100 and ${debt}m recent sleep debt. Prioritize a steady wake time and outdoor morning light."
            }
        }
    }
}
