package com.sleepmind.analytics

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.PI

/**
 * Scientifically grounded circadian, regularity, caffeine pharmacokinetics,
 * MAD outlier detection, and sample-size-guarded behavior correlation engine.
 *
 * Strictly avoids fabricating sleep stages (REM/Deep/Light) from passive phone signals.
 */
object CircadianAndRegularityEngine {

    /**
     * Noon-anchored sleep night representation:
     * onsetMinFromNoon & wakeMinFromNoon are minutes elapsed since 12:00 local time
     * (e.g., 23:30 = 690, 00:00 = 720, 07:15 = 1155), preventing midnight wrap bugs.
     */
    data class NightWindow(
        val dateIso: String,
        val isFreeDay: Boolean,
        val onsetMinFromNoon: Int,
        val wakeMinFromNoon: Int,
        val awakeMin: Int = 0,
        val tags: Set<String> = emptySet()
    ) {
        val tstMin: Int get() = (wakeMinFromNoon - onsetMinFromNoon - awakeMin).coerceAtLeast(0)
        val midpointMinFromNoon: Double get() = (onsetMinFromNoon + wakeMinFromNoon) / 2.0
    }

    data class MctqResult(
        val mswMinFromNoon: Double,
        val msfMinFromNoon: Double,
        val msfScMinFromNoon: Double,
        val socialJetlagMin: Double,
        val chronotypeLabel: String
    )

    data class EnergyPoint(
        val hourOffsetFromWake: Int,
        val alertnessPct: Int,
        val sleepPressurePct: Int
    )

    data class TagAssociation(
        val tag: String,
        val yesCount: Int,
        val noCount: Int,
        val unlocked: Boolean,
        val deltaMinutes: Int?
    )

    /**
     * Phillips et al. (2017) Sleep Regularity Index (SRI) on 5-minute epochs (M = 288/day).
     * Returns value in [-100, +100]; >= 85 is very regular, < 60 is irregular.
     */
    fun computeSri(nights: List<NightWindow>): Double {
        if (nights.size < 2) return 0.0
        val epochsPerDay = 288
        val grid = nights.map { n ->
            BooleanArray(epochsPerDay).also { arr ->
                val startIdx = (n.onsetMinFromNoon / 5).coerceIn(0, epochsPerDay - 1)
                val endIdx = (n.wakeMinFromNoon / 5).coerceIn(0, epochsPerDay - 1)
                for (i in startIdx..endIdx) arr[i] = true
            }
        }
        var matches = 0
        var total = 0
        for (d in 0 until grid.lastIndex) {
            for (i in 0 until epochsPerDay) {
                if (grid[d][i] == grid[d + 1][i]) matches++
                total++
            }
        }
        return if (total == 0) 0.0 else 200.0 * (matches.toDouble() / total - 0.5)
    }

    /**
     * Munich ChronoType Questionnaire (MCTQ) circular midpoint, sleep-corrected
     * chronotype (MSFsc), and absolute Social Jetlag (|MSF - MSW|).
     */
    fun computeMctq(nights: List<NightWindow>): MctqResult {
        val work = nights.filter { !it.isFreeDay }
        val free = nights.filter { it.isFreeDay }
        val msw = work.map { it.midpointMinFromNoon }.average().takeIf { !it.isNaN() } ?: 930.0
        val msf = free.map { it.midpointMinFromNoon }.average().takeIf { !it.isNaN() } ?: msw
        val sdW = work.map { it.tstMin.toDouble() }.average().takeIf { !it.isNaN() } ?: 450.0
        val sdF = free.map { it.tstMin.toDouble() }.average().takeIf { !it.isNaN() } ?: sdW
        val sdWeek = (sdW * 5.0 + sdF * 2.0) / 7.0
        val msfSc = if (sdF > sdW) msf - 0.5 * (sdF - sdWeek) else msf
        val sjlMin = abs(msf - msw)

        val clockHour = (((msfSc + 720.0) % 1440.0 + 1440.0) % 1440.0) / 60.0
        val chronotype = when {
            clockHour < 3.0 -> "Early (Lark)"
            clockHour >= 4.5 -> "Late (Owl)"
            else -> "Intermediate"
        }
        return MctqResult(msw, msf, msfSc, sjlMin, chronotype)
    }

    /**
     * Borbely Two-Process alertness & homeostatic sleep pressure curve anchored to wake time.
     */
    fun computeTwoProcessCurve(rollingDebtMin: Int): List<EnergyPoint> {
        val debtPenalty = ((rollingDebtMin / 600.0) * 0.20).coerceIn(0.0, 0.22)
        var s = 0.22 + debtPenalty
        return (0..24).map { i ->
            val c = 0.55 + 0.30 * sin((2.0 * PI * (i - 1.2)) / 24.0) +
                0.12 * sin((4.0 * PI * (i - 1.5)) / 24.0)
            s = if (i <= 16) 1.0 - (1.0 - s) * exp(-1.0 / 18.2) else s * exp(-1.0 / 4.2)
            val inertia = when (i) { 0 -> 0.22; 1 -> 0.08; else -> 0.0 }
            val alertness = ((0.68 * c - 0.52 * s + 0.54 - inertia) * 100.0).roundToInt().coerceIn(8, 96)
            EnergyPoint(i, alertness, (s * 100.0).roundToInt().coerceIn(0, 100))
        }
    }

    /**
     * Exponential caffeine decay: C(t) = C0 * 0.5^(t / halfLifeHours).
     */
    fun remainingCaffeineMg(initialMg: Double, hoursElapsed: Double, halfLifeHours: Double = 5.0): Double {
        if (initialMg <= 0.0 || halfLifeHours <= 0.0) return 0.0
        return initialMg * 0.5.pow(hoursElapsed.coerceAtLeast(0.0) / halfLifeHours)
    }

    /**
     * Iglewicz & Hoaglin (1993) Modified Z-Score using Median Absolute Deviation (MAD).
     * Values with |M_i| > 3.5 are flagged as anomalous nights without skewing baseline.
     */
    fun modifiedZScores(values: List<Double>): List<Double> {
        if (values.isEmpty()) return emptyList()
        val med = median(values)
        val mad = median(values.map { abs(it - med) })
        if (mad == 0.0) return List(values.size) { 0.0 }
        return values.map { (0.6745 * (it - med)) / mad }
    }

    /**
     * Sample-size-guarded lifestyle tag association (WHOOP pattern: >= 5 yes & >= 5 no days).
     */
    fun computeTagAssociations(
        nights: List<NightWindow>,
        candidateTags: List<String>,
        minSamplePerGroup: Int = 5
    ): List<TagAssociation> = candidateTags.map { tag ->
        val yes = nights.filter { tag in it.tags }
        val no = nights.filter { tag !in it.tags }
        val unlocked = yes.size >= minSamplePerGroup && no.size >= minSamplePerGroup
        val delta = if (unlocked) {
            (yes.map { it.tstMin }.average() - no.map { it.tstMin }.average()).roundToInt()
        } else null
        TagAssociation(tag, yes.size, no.size, unlocked, delta)
    }

    data class NonParametricRhythm(
        val interdailyStability: Double,
        val intradailyVariability: Double
    )

    data class CbtiWindowAdvice(
        val avgEfficiencyPct: Int,
        val recommendedTimeInBedMin: Int,
        val adjustmentMin: Int,
        val summary: String
    )

    data class JetLagDayPlan(
        val dayIndex: Int,
        val targetBedShiftMin: Int,
        val lightGuidance: String
    )

    /**
     * Clean-room non-parametric rest-activity rhythm indices (Van Someren et al.):
     * IS in [0, 1] measures day-to-day coupling; IV in [0, 2] measures fragmentation.
     */
    fun computeNonParametricRhythm(nights: List<NightWindow>): NonParametricRhythm {
        if (nights.size < 2) return NonParametricRhythm(0.0, 0.0)
        val hours = 24
        val series = mutableListOf<Double>()
        val hourlySum = DoubleArray(hours)
        for (n in nights) {
            for (h in 0 until hours) {
                val midMin = h * 60 + 30
                val asleep = midMin in n.onsetMinFromNoon..n.wakeMinFromNoon
                val activity = if (asleep) 0.0 else 1.0
                series.add(activity)
                hourlySum[h] += activity
            }
        }
        val nTotal = series.size.toDouble()
        val meanAll = series.average()
        val totalVar = series.sumOf { (it - meanAll).pow(2) }
        if (totalVar == 0.0) return NonParametricRhythm(1.0, 0.0)

        val hourlyMean = DoubleArray(hours) { hourlySum[it] / nights.size }
        val isNum = nTotal * hourlyMean.sumOf { (it - meanAll).pow(2) }
        val isVal = (isNum / (hours * totalVar)).coerceIn(0.0, 1.0)

        var diffSq = 0.0
        for (i in 1 until series.size) {
            diffSq += (series[i] - series[i - 1]).pow(2)
        }
        val ivVal = ((nTotal * diffSq) / ((nTotal - 1.0) * totalVar)).coerceIn(0.0, 2.0)
        return NonParametricRhythm(isVal, ivVal)
    }

    /**
     * Educational CBT-I sleep efficiency titration rule with a 330 minute (5.5h) safety floor.
     */
    fun computeCbtiWindowAdvice(nights: List<NightWindow>, currentTimeInBedMin: Int): CbtiWindowAdvice {
        if (nights.isEmpty()) {
            return CbtiWindowAdvice(0, currentTimeInBedMin.coerceAtLeast(330), 0, "Log at least 3 nights to unlock efficiency guidance.")
        }
        val effs = nights.map { n ->
            val tib = (n.wakeMinFromNoon - n.onsetMinFromNoon).coerceAtLeast(1)
            (n.tstMin.toDouble() / tib.toDouble()) * 100.0
        }
        val avgEff = effs.average().roundToInt().coerceIn(0, 100)
        val adj = when {
            avgEff >= 90 -> 15
            avgEff < 85 -> -15
            else -> 0
        }
        val rec = (currentTimeInBedMin + adj).coerceIn(330, 600)
        val msg = when {
            adj > 0 -> "Efficiency is strong ($avgEff%). You can safely expand time in bed by 15 minutes."
            adj < 0 -> "Efficiency is below 85% ($avgEff%). Consolidating time in bed by 15 minutes can reduce awake time."
            else -> "Efficiency is balanced ($avgEff%). Hold your current sleep window steady."
        }
        return CbtiWindowAdvice(avgEff, rec, adj, msg)
    }

    /**
     * Multi-day circadian phase shift plan for timezone travel or shift rotations.
     * Caps daily shift at +60m (eastward advance) or -90m (westward delay).
     */
    fun computeJetLagPlan(timezoneShiftHours: Int): List<JetLagDayPlan> {
        val clamped = timezoneShiftHours.coerceIn(-12, 12)
        if (clamped == 0) {
            return listOf(JetLagDayPlan(1, 0, "No timezone shift. Keep your usual morning outdoor light window."))
        }
        val eastward = clamped > 0
        val stepMin = if (eastward) 60 else 90
        val totalMin = abs(clamped) * 60
        val days = ((totalMin + stepMin - 1) / stepMin).coerceIn(1, 7)
        return (1..days).map { d ->
            val shifted = (d * stepMin).coerceAtMost(totalMin) * if (eastward) -1 else 1
            val guide = if (eastward) {
                "Seek bright outdoor light right after wake and dim screens 2h before bed."
            } else {
                "Get bright late afternoon light and avoid bright early morning sun."
            }
            JetLagDayPlan(d, shifted, guide)
        }
    }

    /**
     * Exponential moving average habit strength score (0..100), resilient to occasional misses.
     */
    fun updateHabitStrengthEma(currentStrength: Double, completedToday: Boolean, alpha: Double = 0.15): Double {
        val target = if (completedToday) 100.0 else 0.0
        return (currentStrength * (1.0 - alpha) + target * alpha).coerceIn(0.0, 100.0)
    }

    data class CircadianPhaseEstimate(
        val dlmoHour24: Double,
        val cbtMinHour24: Double,
        val phaseAngleHours: Double
    )

    data class CosinorFitResult(
        val mesor: Double,
        val amplitude: Double,
        val acrophaseHour24: Double,
        val relativeAmplitude: Double
    )

    /**
     * Forger99 simplified Van der Pol circadian oscillator integrator (adapted from Arcascope/circadian, MIT).
     * Estimates Core Body Temperature Minimum (CBTmin) and Dim Light Melatonin Onset (DLMO ~7h prior).
     */
    fun estimateCircadianPhaseForger99(avgOnsetMinFromNoon: Double, avgWakeMinFromNoon: Double): CircadianPhaseEstimate {
        val onsetH = (((avgOnsetMinFromNoon + 720.0) % 1440.0) + 1440.0) % 1440.0 / 60.0
        val wakeH = (((avgWakeMinFromNoon + 720.0) % 1440.0) + 1440.0) % 1440.0 / 60.0
        val tau = 24.2
        val mu = 0.23
        val dt = 0.1
        var x = -1.0
        var xc = 0.0
        var minX = Double.POSITIVE_INFINITY
        var cbtMinHour = (wakeH - 2.0 + 24.0) % 24.0
        val totalSteps = (7 * 24 / dt).toInt()
        for (step in 0 until totalSteps) {
            val t = step * dt
            val hour = t % 24.0
            val asleep = if (onsetH > wakeH) (hour >= onsetH || hour < wakeH) else (hour >= onsetH && hour < wakeH)
            val lux = if (asleep) 0.0 else 250.0
            val bDrive = if (lux > 0.0) 0.16 * (lux / (lux + 100.0)) * (1.0 - 0.4 * x) * (1.0 - 0.4 * xc) else 0.0
            val dx = (PI / 12.0) * (xc + bDrive)
            val dxc = (PI / 12.0) * (mu * (xc - (4.0 / 3.0) * xc * xc * xc) - x * ((24.0 / (0.99669 * tau)).pow(2)) + bDrive * 0.55)
            x += dx * dt
            xc += dxc * dt
            if (t >= 6 * 24.0 && x < minX) {
                minX = x
                cbtMinHour = hour
            }
        }
        val dlmoHour = (cbtMinHour - 7.0 + 24.0) % 24.0
        val phaseAngle = ((onsetH - dlmoHour + 24.0) % 24.0).let { if (it > 12.0) it - 24.0 else it }
        return CircadianPhaseEstimate(dlmoHour, cbtMinHour, phaseAngle)
    }

    /**
     * Least squares 24h Cosinor rhythm fit and Relative Amplitude (RA = (M10 - L5)/(M10 + L5)).
     */
    fun computeCosinorFit(nights: List<NightWindow>): CosinorFitResult {
        if (nights.isEmpty()) return CosinorFitResult(0.5, 0.0, 14.0, 0.0)
        val hourly = DoubleArray(24)
        for (n in nights) {
            for (h in 0 until 24) {
                val noonMin = ((h - 12 + 24) % 24) * 60 + 30
                val awake = noonMin !in n.onsetMinFromNoon..n.wakeMinFromNoon
                hourly[h] += if (awake) 1.0 else 0.0
            }
        }
        for (h in 0 until 24) hourly[h] /= nights.size.toDouble()
        val mesor = hourly.average()
        var sumCos = 0.0
        var sumSin = 0.0
        for (h in 0 until 24) {
            val theta = 2.0 * PI * h / 24.0
            sumCos += (hourly[h] - mesor) * kotlin.math.cos(theta)
            sumSin += (hourly[h] - mesor) * sin(theta)
        }
        val a = (2.0 / 24.0) * sumCos
        val b = (2.0 / 24.0) * sumSin
        val amp = kotlin.math.hypot(a, b)
        val acroH = (((kotlin.math.atan2(b, a) * 24.0) / (2.0 * PI)) + 24.0) % 24.0
        var max10 = 0.0
        var min5 = Double.POSITIVE_INFINITY
        for (start in 0 until 24) {
            var s10 = 0.0
            for (k in 0 until 10) s10 += hourly[(start + k) % 24]
            if (s10 / 10.0 > max10) max10 = s10 / 10.0
            var s5 = 0.0
            for (k in 0 until 5) s5 += hourly[(start + k) % 24]
            if (s5 / 5.0 < min5) min5 = s5 / 5.0
        }
        val ra = if (max10 + min5 > 0.0) ((max10 - min5) / (max10 + min5)).coerceIn(0.0, 1.0) else 0.0
        return CosinorFitResult(mesor, amp, acroH, ra)
    }

    /**
     * Cole Kripke (1992) published clinical actigraphy epoch sleep scorer.
     */
    fun scoreEpochsColeKripke(activityCounts: DoubleArray): BooleanArray {
        val weights = doubleArrayOf(106.0, 54.0, 58.0, 76.0, 230.0, 74.0, 67.0)
        val offsets = intArrayOf(-4, -3, -2, -1, 0, 1, 2)
        return BooleanArray(activityCounts.size) { i ->
            var sum = 0.0
            for (k in weights.indices) {
                val idx = (i + offsets[k]).coerceIn(0, activityCounts.lastIndex)
                sum += weights[k] * activityCounts[idx]
            }
            (0.001 * sum) < 1.0
        }
    }

    /**
     * Open mHealth (omh:sleep-episode:1.0, Apache 2.0) JSON local backup exporter.
     */
    fun exportOpenMHealthJson(nights: List<NightWindow>): String {
        val items = nights.joinToString(",\n") { n ->
            "  {\"schema_id\":{\"namespace\":\"omh\",\"name\":\"sleep-episode\",\"version\":\"1.0\"},\"body\":{\"date\":\"${n.dateIso}\",\"total_sleep_time\":{\"value\":${n.tstMin},\"unit\":\"min\"},\"awake_time\":{\"value\":${n.awakeMin},\"unit\":\"min\"},\"onset_min_from_noon\":${n.onsetMinFromNoon},\"wake_min_from_noon\":${n.wakeMinFromNoon}}}"
        }
        return "[\n$items\n]"
    }

    /**
     * Zero dependency RFC 5545 .ics calendar file generator for target bedtime routine.
     */
    fun generateBedtimeIcs(bedtimeHour: Int, bedtimeMinute: Int, windDownMinutes: Int = 30): String {
        val total = (bedtimeHour * 60 + bedtimeMinute - windDownMinutes + 1440) % 1440
        val start = "%02d%02d00".format(total / 60, total % 60)
        val end = "%02d%02d00".format(bedtimeHour, bedtimeMinute)
        return listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//SleepMind//Offline Circadian Schedule//EN",
            "BEGIN:VEVENT",
            "SUMMARY:SleepMind Wind Down Window",
            "DESCRIPTION:Dim lights and prepare for sleep. Generated locally by SleepMind.",
            "DTSTART:20261224T$start",
            "DTEND:20261224T$end",
            "RRULE:FREQ=DAILY",
            "END:VEVENT",
            "END:VCALENDAR"
        ).joinToString("\r\n")
    }

    data class CircularSummary(
        val circularMeanHour24: Double,
        val circularSdHours: Double,
        val resultantLengthR: Double
    )

    data class LightPrcWindows(
        val dlmoHour24: Double,
        val cbtMinHour24: Double,
        val advanceSeekStartHour24: Double,
        val advanceSeekEndHour24: Double,
        val delayAvoidStartHour24: Double,
        val delayAvoidEndHour24: Double
    )

    data class ExtendedMctqSummary(
        val signedSjlRelMin: Double,
        val weeklySleepLossMin: Double,
        val msfScValid: Boolean
    )

    /**
     * ropensci/mctq (MIT): Signed relative Social Jetlag with shorter-interval circular wrap (-12h, +12h],
     * Weekly Sleep Loss (SLoss_week), and free-day alarm validity guard.
     */
    fun computeExtendedMctq(nights: List<NightWindow>, alarmUsedOnFreeDays: Boolean = false): ExtendedMctqSummary {
        val work = nights.filter { !it.isFreeDay }
        val free = nights.filter { it.isFreeDay }
        val msw = work.map { it.midpointMinFromNoon }.average().takeIf { !it.isNaN() } ?: 930.0
        val msf = free.map { it.midpointMinFromNoon }.average().takeIf { !it.isNaN() } ?: msw
        val delta = (((msf - msw) % 1440.0) + 1440.0) % 1440.0
        val sjlRel = if (delta <= 720.0) delta else delta - 1440.0

        val wd = work.size.coerceIn(0, 7).let { if (it == 0 && free.isEmpty()) 5 else (5).coerceAtMost(7) }
        val fd = 7 - wd
        val sdW = work.map { it.tstMin.toDouble() }.average().takeIf { !it.isNaN() } ?: 450.0
        val sdF = free.map { it.tstMin.toDouble() }.average().takeIf { !it.isNaN() } ?: sdW
        val sdWeek = (sdW * wd + sdF * fd) / 7.0
        val sLoss = if (sdWeek > sdW) (sdWeek - sdW) * wd else (sdWeek - sdF) * fd
        return ExtendedMctqSummary(sjlRel, sLoss.coerceAtLeast(0.0), !alarmUsedOnFreeDays)
    }

    /**
     * circadia-bio/zeitR (MIT): Unit circle circular mean, resultant vector length R,
     * and Mardia circular SD in hours (prevents midnight wrap artifacts).
     */
    fun computeCircularClockStats(hours24: List<Double>): CircularSummary {
        if (hours24.isEmpty()) return CircularSummary(0.0, 0.0, 1.0)
        var cSum = 0.0
        var sSum = 0.0
        for (h in hours24) {
            val theta = ((((h % 24.0) + 24.0) % 24.0) * 2.0 * PI) / 24.0
            cSum += kotlin.math.cos(theta)
            sSum += sin(theta)
        }
        val cBar = cSum / hours24.size
        val sBar = sSum / hours24.size
        val meanH = ((kotlin.math.atan2(sBar, cBar) * 24.0 / (2.0 * PI)) + 24.0) % 24.0
        val rBar = kotlin.math.hypot(cBar, sBar).coerceIn(1e-9, 1.0)
        val sdH = if (hours24.size < 2) 0.0 else kotlin.math.sqrt(-2.0 * kotlin.math.ln(rBar)) * (24.0 / (2.0 * PI))
        return CircularSummary(meanH, sdH, rBar)
    }

    /**
     * Arcascope/circadian (MIT): Full 3-state (x, xc, n) Forger99 RK4 integrator with photoreceptor
     * adaptation and Phase Response Curve (PRC) light seek / light avoid windows anchored to CBTmin.
     */
    fun computeForger99Rk4LightPrc(avgOnsetMinFromNoon: Double, avgWakeMinFromNoon: Double): LightPrcWindows {
        val onsetH = (((avgOnsetMinFromNoon + 720.0) % 1440.0) + 1440.0) % 1440.0 / 60.0
        val wakeH = (((avgWakeMinFromNoon + 720.0) % 1440.0) + 1440.0) % 1440.0 / 60.0
        val tau = 24.2; val mu = 0.23; val g = 33.75; val alpha0 = 0.05; val beta = 0.0075
        val pExp = 0.50; val i0 = 9500.0; val kDrive = 0.55; val dt = 0.1
        var x = -0.0843259; var xc = -1.09607546; var nState = 0.45584306

        fun deriv(sX: Double, sXc: Double, sN: Double, lux: Double): Triple<Double, Double, Double> {
            val alpha = if (lux > 0.0) alpha0 * (lux / i0).pow(pExp) else 0.0
            val bHat = g * (1.0 - sN) * alpha * (1.0 - 0.4 * sX) * (1.0 - 0.4 * sXc)
            val dx = (PI / 12.0) * (sXc + bHat)
            val freqSq = (24.0 / (0.99669 * tau)).pow(2)
            val dxc = (PI / 12.0) * (mu * (sXc - (4.0 / 3.0) * sXc * sXc * sXc) - sX * (freqSq + kDrive * bHat))
            val dn = 60.0 * (alpha * (1.0 - sN) - beta * sN)
            return Triple(dx, dxc, dn)
        }

        var minX = Double.POSITIVE_INFINITY
        var cbtMinH = (wakeH - 2.0 + 24.0) % 24.0
        val steps = (10 * 24 / dt).toInt()
        for (step in 0 until steps) {
            val t = step * dt
            val hour = t % 24.0
            val asleep = if (onsetH > wakeH) (hour >= onsetH || hour < wakeH) else (hour >= onsetH && hour < wakeH)
            val lux = if (asleep) 0.0 else 300.0
            val k1 = deriv(x, xc, nState, lux)
            val k2 = deriv(x + 0.5 * dt * k1.first, xc + 0.5 * dt * k1.second, nState + 0.5 * dt * k1.third, lux)
            val k3 = deriv(x + 0.5 * dt * k2.first, xc + 0.5 * dt * k2.second, nState + 0.5 * dt * k2.third, lux)
            val k4 = deriv(x + dt * k3.first, xc + dt * k3.second, nState + dt * k3.third, lux)
            x += (dt / 6.0) * (k1.first + 2 * k2.first + 2 * k3.first + k4.first)
            xc += (dt / 6.0) * (k1.second + 2 * k2.second + 2 * k3.second + k4.second)
            nState = (nState + (dt / 6.0) * (k1.third + 2 * k2.third + 2 * k3.third + k4.third)).coerceIn(0.0, 1.0)
            if (t >= 9 * 24.0 && x < minX) {
                minX = x
                cbtMinH = hour
            }
        }
        val dlmoH = (cbtMinH - 7.0 + 24.0) % 24.0
        return LightPrcWindows(
            dlmoHour24 = dlmoH,
            cbtMinHour24 = cbtMinH,
            advanceSeekStartHour24 = cbtMinH,
            advanceSeekEndHour24 = (cbtMinH + 3.0) % 24.0,
            delayAvoidStartHour24 = (cbtMinH - 3.0 + 24.0) % 24.0,
            delayAvoidEndHour24 = cbtMinH
        )
    }

    /**
     * wadpac/GGIR (Apache-2.0): Sadeh (1994) 11-minute centered window sleep epoch scorer.
     */
    fun scoreEpochsSadeh1994(activityCounts: DoubleArray): BooleanArray {
        val n = activityCounts.size
        val capped = DoubleArray(n) { activityCounts[it].coerceIn(0.0, 300.0) }
        return BooleanArray(n) { i ->
            if (i < 5 || i + 5 >= n) return@BooleanArray false
            var sum = 0.0
            var nat = 0
            for (k in (i - 5)..(i + 5)) {
                sum += capped[k]
                if (capped[k] > 50.0 && capped[k] < 100.0) nat++
            }
            val meanW5 = sum / 11.0
            var sumLast = 0.0
            for (k in i..(i + 5)) sumLast += capped[k]
            val meanLast = sumLast / 6.0
            var varLast = 0.0
            for (k in i..(i + 5)) varLast += (capped[k] - meanLast).pow(2)
            val sdLast = kotlin.math.sqrt(varLast / 5.0)
            val logAct = kotlin.math.ln(capped[i] + 1.0)
            val ps = 7.601 - 0.065 * meanW5 - 1.08 * nat - 0.056 * sdLast - 0.703 * logAct
            ps >= 0.0
        }
    }

    /**
     * Clean room Lim et al. (2011) Rest-to-Activity Fragmentation Probability (k_RA)
     * and Winnebeck (2018) LIDS transform helper.
     */
    fun computeRestFragmentationKra(isAsleepEpochs: BooleanArray): Double {
        if (isAsleepEpochs.size < 2) return 0.0
        var restEpochs = 0
        var restToWakeTransitions = 0
        for (i in 0 until isAsleepEpochs.lastIndex) {
            if (isAsleepEpochs[i]) {
                restEpochs++
                if (!isAsleepEpochs[i + 1]) restToWakeTransitions++
            }
        }
        return if (restEpochs == 0) 0.0 else (restToWakeTransitions.toDouble() / restEpochs.toDouble()).coerceIn(0.0, 1.0)
    }

    fun lidsTransform(activityCount: Double): Double = 100.0 / (activityCount.coerceAtLeast(0.0) + 1.0)

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
