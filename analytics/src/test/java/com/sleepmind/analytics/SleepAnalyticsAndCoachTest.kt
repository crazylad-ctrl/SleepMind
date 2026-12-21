package com.sleepmind.analytics

import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.NighttimeInterruption
import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SleepAnalyticsAndCoachTest {

    private val zone = ZoneId.of("Asia/Kathmandu")
    private val goal = SleepGoalConfig(targetSleepMinutes = 480)
    private val analytics = SleepAnalyticsEngine()
    private val correlation = PhoneSleepCorrelationAnalyzer()
    private val coach = AiSleepCoachEngine()

    private fun makeSession(
        daysAgo: Long,
        bedHour: Int,
        bedMin: Int,
        sleepMinutes: Int,
        interruptions: Int = 0
    ): SleepSession {
        val wakeDate = LocalDate.of(2026, 12, 21).minusDays(daysAgo)
        val bedDate = if (bedHour >= 18) wakeDate.minusDays(1) else wakeDate
        val bedMs = ZonedDateTime.of(bedDate, LocalTime.of(bedHour, bedMin), zone).toInstant().toEpochMilli()
        val wakeMs = bedMs + (sleepMinutes + 18) * 60_000L
        val intrs = (0 until interruptions).map {
            NighttimeInterruption(timestampEpochMs = bedMs + (it + 1) * 3_600_000L, durationMs = 120_000L)
        }
        return SleepSession(
            dateIso = wakeDate.toString(),
            bedtimeEpochMs = bedMs,
            estimatedSleepOnsetEpochMs = bedMs + 18 * 60_000L,
            wakeUpEpochMs = wakeMs,
            lastNightInteractionEpochMs = bedMs,
            firstMorningInteractionEpochMs = wakeMs,
            timeInBedMinutes = sleepMinutes + 18,
            estimatedSleepMinutes = sleepMinutes,
            confidenceScore = 82,
            confidenceLevel = ConfidenceLevel.HIGH,
            uncertaintyMinutes = 15,
            interruptions = intrs
        )
    }

    @Test
    fun `transparent sleep score sums all 6 factors accurately`() {
        val s = makeSession(0, 23, 0, 480, interruptions = 0)
        val daily = analytics.computeDaily(s, listOf(s), goal, zone)
        assertEquals(6, daily.score.factors.size)
        assertEquals(daily.score.totalScore, daily.score.factors.sumOf { it.earnedPoints })
        assertTrue(daily.score.totalScore >= 85)
        assertEquals(0, daily.sleepDebtMinutes)
    }

    @Test
    fun `weekly metrics calculate sleep debt and week-over-week delta`() {
        val sessions = listOf(
            makeSession(8, 23, 0, 460),
            makeSession(7, 23, 10, 470),
            makeSession(3, 23, 0, 390),
            makeSession(2, 23, 15, 420),
            makeSession(1, 23, 30, 390),
            makeSession(0, 23, 45, 400)
        )
        val weekly = analytics.computeWeekly(sessions, goal, zone)
        assertEquals(6, weekly.nightsTracked)
        assertTrue(weekly.accumulatedSleepDebtMinutes > 300)
        assertNotNull(weekly.avgBedtimeMinuteOfDay)
        assertNotNull(weekly.mostConsistentDateIso)
    }

    @Test
    fun `phone correlation enforces minimum 5-night sample guardrail`() {
        val few = listOf(makeSession(1, 23, 0, 450), makeSession(0, 0, 30, 380))
        val reportFew = correlation.analyze(few, emptyList(), zone)
        assertNull(reportFew.pearsonR)
        assertTrue(reportFew.insightText.contains("5 nights"))

        val enough = listOf(
            makeSession(5, 22, 45, 480),
            makeSession(4, 23, 0, 470),
            makeSession(3, 23, 15, 460),
            makeSession(2, 0, 30, 390),
            makeSession(1, 1, 0, 370),
            makeSession(0, 0, 45, 385)
        )
        val reportEnough = correlation.analyze(enough, emptyList(), zone)
        assertNotNull(reportEnough.pearsonR)
        assertNotNull(reportEnough.lateNightSleepDifferenceMinutes)
        assertTrue(reportEnough.lateNightSleepDifferenceMinutes!! < -40)
        assertTrue(reportEnough.insightText.contains("after midnight"))
    }

    @Test
    fun `offline AI coach flags bedtime drift and target shortfall without API key`() {
        val sessions = listOf(
            makeSession(5, 22, 30, 430, 2),
            makeSession(4, 22, 45, 420, 2),
            makeSession(3, 23, 0, 410, 2),
            makeSession(2, 23, 45, 400, 2),
            makeSession(1, 0, 15, 390, 2),
            makeSession(0, 0, 30, 380, 2)
        )
        val recs = coach.generateRecommendations(sessions, emptyList(), goal, zone)
        assertTrue(recs.any { it.category == CoachCategory.SCHEDULE_DRIFT })
        assertTrue(recs.any { it.category == CoachCategory.SLEEP_DURATION })
        assertTrue(recs.any { it.category == CoachCategory.NIGHTTIME_PHONE })
    }
}
