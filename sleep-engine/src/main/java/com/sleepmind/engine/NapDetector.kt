package com.sleepmind.engine

import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.NapRecord
import com.sleepmind.core.model.NapSource
import com.sleepmind.core.model.PhoneActivityEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Detects possible daytime naps (20 to 150 minutes of clean daytime inactivity between 11:00 and 18:30).
 * Always flagged as unconfirmed until the user verifies.
 */
class NapDetector {
    fun detectPossibleNaps(
        date: LocalDate,
        zoneId: ZoneId,
        events: List<PhoneActivityEvent>
    ): List<NapRecord> {
        val sorted = events
            .filter { Instant.ofEpochMilli(it.timestampEpochMs).atZone(zoneId).toLocalDate() == date }
            .sortedBy { it.timestampEpochMs }
        if (sorted.size < 2) return emptyList()

        val naps = mutableListOf<NapRecord>()
        for (i in 0 until sorted.size - 1) {
            val curr = sorted[i]
            val next = sorted[i + 1]
            if (curr.eventType != EventType.SCREEN_OFF && curr.eventType != EventType.DEVICE_LOCKED) continue
            val startZdt = Instant.ofEpochMilli(curr.timestampEpochMs).atZone(zoneId)
            val endZdt = Instant.ofEpochMilli(next.timestampEpochMs).atZone(zoneId)
            val durationMin = ((next.timestampEpochMs - curr.timestampEpochMs) / 60_000L).toInt()

            val inNapWindow = startZdt.hour in 11..17 && endZdt.hour in 11..19
            if (inNapWindow && durationMin in 20..150) {
                naps.add(
                    NapRecord(
                        dateIso = date.toString(),
                        startEpochMs = curr.timestampEpochMs,
                        endEpochMs = next.timestampEpochMs,
                        durationMinutes = durationMin,
                        source = NapSource.AUTO_DETECTED,
                        confidenceScore = if (durationMin in 25..90) 58 else 42,
                        confirmed = false,
                        note = "Detected daytime screen inactivity; tap to confirm or dismiss."
                    )
                )
            }
        }
        return naps
    }
}
