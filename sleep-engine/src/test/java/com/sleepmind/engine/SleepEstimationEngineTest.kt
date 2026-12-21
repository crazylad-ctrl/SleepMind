package com.sleepmind.engine

import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import com.sleepmind.core.model.SleepStageSegment
import com.sleepmind.core.model.SleepStageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SleepEstimationEngineTest {

    private val zone = ZoneId.of("Asia/Kathmandu")
    private val wakeDate = LocalDate.of(2026, 12, 21)
    private val engine = SleepEstimationEngine()
    private val feedbackEngine = CalibrationFeedbackEngine()

    private fun ts(dayOffset: Long, hour: Int, minute: Int, z: ZoneId = zone): Long {
        return ZonedDateTime.of(wakeDate.plusDays(dayOffset), LocalTime.of(hour, minute), z)
            .toInstant().toEpochMilli()
    }

    private fun ev(dayOffset: Long, hour: Int, minute: Int, type: EventType, z: ZoneId = zone): PhoneActivityEvent {
        return PhoneActivityEvent(
            timestampEpochMs = ts(dayOffset, hour, minute, z),
            eventType = type,
            timezoneId = z.id
        )
    }

    @Test
    fun `1 normal sleep estimates bedtime onset wake and never fabricates stages`() {
        val events = listOf(
            ev(-1, 22, 30, EventType.DEVICE_UNLOCKED),
            ev(-1, 23, 42, EventType.SCREEN_OFF),
            ev(-1, 23, 44, EventType.POWER_CONNECTED),
            ev(0, 7, 15, EventType.DEVICE_UNLOCKED),
            ev(0, 7, 25, EventType.SCREEN_OFF)
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )

        val session = result.session
        assertNotNull(session)
        assertEquals(453, session!!.timeInBedMinutes) // 23:42 -> 07:15 = 7h 33m
        assertEquals(435, session.estimatedSleepMinutes) // minus 18m default onset latency = 7h 15m
        assertTrue(session.confidenceScore >= 75)
        assertEquals(ConfidenceLevel.HIGH, session.confidenceLevel)
        assertTrue("Passive detection must never fabricate sleep stages", session.stages.isEmpty())
        assertTrue(session.supportingEvidence.isNotEmpty())
        assertTrue(session.alternativeExplanations.isNotEmpty())
    }

    @Test
    fun `2 late night phone use after midnight shifts estimate accurately`() {
        val events = listOf(
            ev(-1, 23, 15, EventType.SCREEN_ON),
            ev(0, 1, 30, EventType.DEVICE_UNLOCKED),
            ev(0, 1, 45, EventType.SCREEN_OFF),
            ev(0, 8, 30, EventType.DEVICE_UNLOCKED)
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )
        val session = result.session
        assertNotNull(session)
        assertEquals(405, session!!.timeInBedMinutes) // 01:45 -> 08:30 = 6h 45m
        assertEquals(387, session.estimatedSleepMinutes)
    }

    @Test
    fun `3 early morning brief phone check followed by more sleep merges into full night`() {
        val events = listOf(
            ev(-1, 23, 0, EventType.SCREEN_OFF),
            ev(0, 5, 10, EventType.DEVICE_UNLOCKED),
            ev(0, 5, 11, EventType.SCREEN_OFF),
            ev(0, 7, 15, EventType.DEVICE_UNLOCKED)
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )
        val session = result.session
        assertNotNull(session)
        assertEquals(495, session!!.timeInBedMinutes) // 23:00 -> 07:15
        assertEquals(1, session.interruptions.size)
    }

    @Test
    fun `4 multiple nighttime unlocks are detected and penalize sleep duration`() {
        val events = listOf(
            ev(-1, 23, 0, EventType.SCREEN_OFF),
            ev(0, 1, 20, EventType.DEVICE_UNLOCKED),
            ev(0, 1, 25, EventType.SCREEN_OFF),
            ev(0, 3, 10, EventType.DEVICE_UNLOCKED),
            ev(0, 3, 18, EventType.SCREEN_OFF),
            ev(0, 4, 45, EventType.DEVICE_UNLOCKED),
            ev(0, 4, 46, EventType.SCREEN_OFF),
            ev(0, 6, 45, EventType.DEVICE_UNLOCKED)
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )
        val session = result.session
        assertNotNull(session)
        assertEquals(3, session!!.interruptions.size)
        assertTrue(session.estimatedSleepMinutes < session.timeInBedMinutes - 25)
    }

    @Test
    fun `5 phone left unused during the day is rejected as nighttime sleep`() {
        val events = listOf(
            ev(0, 9, 30, EventType.SCREEN_OFF),
            ev(0, 16, 30, EventType.DEVICE_UNLOCKED)
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )
        assertNull(result.session)
        assertNotNull(result.rejectedReason)
    }

    @Test
    fun `6 missing event history returns null with clear explanation`() {
        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, emptyList())
        )
        assertNull(result.session)
        assertTrue(result.rejectedReason!!.contains("Insufficient"))
    }

    @Test
    fun `7 travel and timezone changes are detected and reflected in evidence`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val events = listOf(
            ev(-1, 23, 0, EventType.SCREEN_OFF, zone),
            ev(0, 6, 30, EventType.DEVICE_UNLOCKED, tokyo).copy(
                timestampEpochMs = ts(0, 6, 30, zone) // arrived in new timezone
            )
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        )
        val session = result.session
        assertNotNull(session)
        assertTrue(session!!.supportingEvidence.any { it.contains("Timezone transition") })
    }

    @Test
    fun `8 manual sleep correction updates session and calibrates profile biases`() {
        val events = listOf(
            ev(-1, 23, 0, EventType.SCREEN_OFF),
            ev(0, 7, 0, EventType.DEVICE_UNLOCKED)
        )
        val base = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(wakeDate, zone, events)
        ).session!!

        val (corrected, updatedProfile) = feedbackEngine.applyManualCorrection(
            original = base,
            correctedBedtimeMs = base.bedtimeEpochMs + 30 * 60_000L,
            correctedWakeUpMs = base.wakeUpEpochMs - 15 * 60_000L,
            profile = CalibrationProfile()
        )

        assertTrue(corrected.isUserCorrected)
        assertEquals(SleepSource.MANUAL_CORRECTION, corrected.source)
        assertEquals(1, updatedProfile.correctionCount)
        assertTrue(updatedProfile.bedtimeBiasMinutes > 0)
        assertTrue(updatedProfile.wakeBiasMinutes < 0)

        val afterClass = feedbackEngine.applyInterruptionClassification(
            classification = InterruptionClassification.ACCIDENTAL_UNLOCK,
            durationMs = 15_000L,
            profile = updatedProfile
        )
        assertEquals(1, afterClass.accidentalUnlockCount)
    }

    @Test
    fun `9 conflicting Health Connect wearable record takes precedence and preserves provenance`() {
        val events = listOf(
            ev(-1, 22, 0, EventType.SCREEN_OFF),
            ev(0, 7, 30, EventType.DEVICE_UNLOCKED)
        )
        val wearableStart = ts(-1, 23, 30)
        val wearableEnd = ts(0, 6, 30)
        val hcSession = SleepSession(
            dateIso = wakeDate.toString(),
            bedtimeEpochMs = wearableStart,
            estimatedSleepOnsetEpochMs = wearableStart,
            wakeUpEpochMs = wearableEnd,
            lastNightInteractionEpochMs = wearableStart,
            firstMorningInteractionEpochMs = wearableEnd,
            timeInBedMinutes = 420,
            estimatedSleepMinutes = 400,
            confidenceScore = 96,
            confidenceLevel = ConfidenceLevel.HIGH,
            uncertaintyMinutes = 5,
            source = SleepSource.HEALTH_CONNECT_WEARABLE,
            sourceAppPackage = "com.wearable.health",
            stages = listOf(
                SleepStageSegment(startEpochMs = wearableStart, endEpochMs = wearableStart + 120 * 60_000L, stageType = SleepStageType.DEEP),
                SleepStageSegment(startEpochMs = wearableStart + 120 * 60_000L, endEpochMs = wearableEnd, stageType = SleepStageType.LIGHT)
            )
        )

        val result = engine.estimateForWakeDate(
            SleepEstimationEngine.EstimationInput(
                wakeDate = wakeDate,
                zoneId = zone,
                events = events,
                healthConnectCandidates = listOf(hcSession)
            )
        )
        val reconciled = result.session
        assertNotNull(reconciled)
        assertEquals(SleepSource.HEALTH_CONNECT_WEARABLE, reconciled!!.source)
        assertEquals(400, reconciled.estimatedSleepMinutes)
        assertEquals(2, reconciled.stages.size)
        assertNotNull(reconciled.conflictNote)
        assertTrue(reconciled.conflictNote!!.contains("Reconciled"))
    }
}
