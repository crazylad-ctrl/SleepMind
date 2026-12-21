package com.sleepmind.analytics

import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ScreenSleepScatterPoint(
    val dateIso: String,
    val lastPhoneMinutesAfter18h: Float,
    val sleepDurationHours: Float,
    val preSleepUsageMinutes: Int,
    val nighttimeUnlocks: Int
)

data class PhoneSleepCorrelationReport(
    val sampleSize: Int,
    val scatterPoints: List<ScreenSleepScatterPoint>,
    val pearsonR: Double?,
    val lateNightSleepDifferenceMinutes: Int?,
    val avgNighttimeUnlocks: Double,
    val avgNighttimeScreenMinutes: Double,
    val insightText: String,
    val correlationDisclaimer: String = "Observed patterns reflect statistical correlation in your logged history, not proven causation."
)

class PhoneSleepCorrelationAnalyzer {

    fun analyze(
        sessions: List<SleepSession>,
        events: List<PhoneActivityEvent>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PhoneSleepCorrelationReport {
        if (sessions.isEmpty()) {
            return PhoneSleepCorrelationReport(
                sampleSize = 0,
                scatterPoints = emptyList(),
                pearsonR = null,
                lateNightSleepDifferenceMinutes = null,
                avgNighttimeUnlocks = 0.0,
                avgNighttimeScreenMinutes = 0.0,
                insightText = "Track at least 5 nights to analyze how late-night phone usage relates to your sleep duration."
            )
        }

        val points = sessions.map { s ->
            val lastMin = TimeUtils.minuteOfDay(s.lastNightInteractionEpochMs, zoneId)
            val after18h = if (lastMin >= 18 * 60) lastMin - 18 * 60 else lastMin + 6 * 60
            val preStart = s.lastNightInteractionEpochMs - 2 * 3_600_000L
            val preEvents = events.filter { it.timestampEpochMs in preStart..s.lastNightInteractionEpochMs }
            val preUsageMin = (preEvents.sumOf { it.durationMs } / 60_000L).toInt()
                .coerceAtLeast((preEvents.size * 3).coerceAtMost(90))
            ScreenSleepScatterPoint(
                dateIso = s.dateIso,
                lastPhoneMinutesAfter18h = after18h.toFloat(),
                sleepDurationHours = s.estimatedSleepMinutes / 60f,
                preSleepUsageMinutes = preUsageMin,
                nighttimeUnlocks = s.interruptions.sumOf { it.unlockCount }
            )
        }

        val avgUnlocks = points.map { it.nighttimeUnlocks }.average()
        val avgNightScreenMin = sessions.map { s ->
            s.interruptions.sumOf { it.durationMs } / 60_000.0
        }.average()

        if (points.size < 5) {
            return PhoneSleepCorrelationReport(
                sampleSize = points.size,
                scatterPoints = points,
                pearsonR = null,
                lateNightSleepDifferenceMinutes = null,
                avgNighttimeUnlocks = avgUnlocks,
                avgNighttimeScreenMinutes = avgNightScreenMin,
                insightText = "Collecting baseline (${points.size}/5 nights needed before generating phone-vs-sleep correlation insights)."
            )
        }

        val r = computePearson(
            points.map { it.lastPhoneMinutesAfter18h.toDouble() },
            points.map { it.sleepDurationHours.toDouble() }
        )

        val lateNights = points.filter { it.lastPhoneMinutesAfter18h >= 360f }
        val earlierNights = points.filter { it.lastPhoneMinutesAfter18h < 360f }
        val diffMin = if (lateNights.size >= 2 && earlierNights.size >= 2) {
            ((lateNights.map { it.sleepDurationHours }.average() -
                earlierNights.map { it.sleepDurationHours }.average()) * 60.0).roundToInt()
        } else null

        val insight = when {
            diffMin != null && diffMin <= -15 ->
                "You slept approximately ${abs(diffMin)} minutes less on nights when your last phone interaction occurred after midnight (n=${points.size} nights)."
            diffMin != null && diffMin >= 15 ->
                "On nights with phone use after midnight, your estimated sleep was about ${diffMin} minutes longer, often paired with later wake-ups (n=${points.size} nights)."
            r != null && r <= -0.35 ->
                "Later evening phone activity is moderately associated with shorter sleep duration (r=${"%.2f".format(r)})."
            else ->
                "No strong linear link detected yet between last phone interaction time and sleep duration across your last ${points.size} nights."
        }

        return PhoneSleepCorrelationReport(
            sampleSize = points.size,
            scatterPoints = points,
            pearsonR = r,
            lateNightSleepDifferenceMinutes = diffMin,
            avgNighttimeUnlocks = avgUnlocks,
            avgNighttimeScreenMinutes = avgNightScreenMin,
            insightText = insight
        )
    }

    private fun computePearson(xs: List<Double>, ys: List<Double>): Double? {
        if (xs.size != ys.size || xs.size < 3) return null
        val meanX = xs.average()
        val meanY = ys.average()
        var num = 0.0
        var denX = 0.0
        var denY = 0.0
        for (i in xs.indices) {
            val dx = xs[i] - meanX
            val dy = ys[i] - meanY
            num += dx * dy
            denX += dx * dx
            denY += dy * dy
        }
        val denom = sqrt(denX * denY)
        return if (denom > 1e-9) (num / denom).coerceIn(-1.0, 1.0) else null
    }
}
