package com.sleepmind.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TimeUtils {
    private val clockFormatter = DateTimeFormatter.ofPattern("h:mm a")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d")

    fun formatDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h 0m"
            else -> "${mins}m"
        }
    }

    fun formatSignedMinutes(deltaMinutes: Int): String {
        val sign = if (deltaMinutes >= 0) "+" else "-"
        val abs = kotlin.math.abs(deltaMinutes)
        return "$sign${formatDuration(abs)}"
    }

    fun formatClockTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(clockFormatter)
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val time = LocalTime.of(normalized / 60, normalized % 60)
        return time.format(clockFormatter)
    }

    fun formatShortDate(dateIso: String): String {
        return runCatching { LocalDate.parse(dateIso).format(shortDateFormatter) }.getOrDefault(dateIso)
    }

    fun minuteOfDay(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        return zdt.hour * 60 + zdt.minute
    }

    /**
     * Circular mean for clock times (handles midnight wrap-around such as 23:30 and 00:30 -> 00:00).
     */
    fun circularMeanMinuteOfDay(minutesOfDay: List<Int>): Int? {
        if (minutesOfDay.isEmpty()) return null
        var sumSin = 0.0
        var sumCos = 0.0
        for (m in minutesOfDay) {
            val angle = (((m % 1440) + 1440) % 1440) / 1440.0 * 2.0 * PI
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        val meanAngle = atan2(sumSin / minutesOfDay.size, sumCos / minutesOfDay.size)
        val positiveAngle = if (meanAngle < 0) meanAngle + 2.0 * PI else meanAngle
        return ((positiveAngle / (2.0 * PI)) * 1440.0).roundToInt() % 1440
    }

    /**
     * Circular standard deviation in minutes for clock times across midnight.
     */
    fun circularStdDevMinutes(minutesOfDay: List<Int>): Double {
        if (minutesOfDay.size < 2) return 0.0
        val mean = circularMeanMinuteOfDay(minutesOfDay) ?: return 0.0
        val sqDiffs = minutesOfDay.map { m ->
            val diff = circularDeltaMinutes(m, mean).toDouble()
            diff * diff
        }
        return sqrt(sqDiffs.average())
    }

    /**
     * Signed shortest difference (a - b) on a 24-hour clock in [-720, +720].
     */
    fun circularDeltaMinutes(aMinute: Int, bMinute: Int): Int {
        var diff = ((aMinute - bMinute) % 1440 + 1440) % 1440
        if (diff > 720) diff -= 1440
        return diff
    }
}
