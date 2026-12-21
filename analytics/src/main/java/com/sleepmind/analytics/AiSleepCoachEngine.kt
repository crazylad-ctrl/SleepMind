package com.sleepmind.analytics

import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.util.TimeUtils
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CoachCategory {
    SCHEDULE_DRIFT,
    SLEEP_DURATION,
    NIGHTTIME_PHONE,
    CONSISTENCY,
    SUBJECTIVE_SYNC
}

data class CoachRecommendation(
    val id: String,
    val title: String,
    val rationale: String,
    val actionStep: String,
    val category: CoachCategory,
    val baselineMetricMinutes: Int? = null,
    val outcomeSummary: String? = null
)

data class DailySleepReport(
    val dateIso: String,
    val headline: String,
    val summary: String,
    val score: Int
)

data class WeeklySleepReview(
    val headline: String,
    val highlights: List<String>,
    val focusForNextWeek: String
)

class AiSleepCoachEngine(
    private val analyticsEngine: SleepAnalyticsEngine = SleepAnalyticsEngine()
) {
    fun generateRecommendations(
        sessionsChronological: List<SleepSession>,
        journals: List<SleepJournalEntry>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<CoachRecommendation> {
        if (sessionsChronological.isEmpty()) {
            return listOf(
                CoachRecommendation(
                    id = "onboarding_baseline",
                    title = "Build your 3-night sleep baseline",
                    rationale = "SleepMind has not recorded enough nights yet to detect personal schedule drift or phone-usage patterns.",
                    actionStep = "Keep Usage Access enabled overnight; your first morning estimate will appear automatically after you unlock your phone.",
                    category = CoachCategory.CONSISTENCY
                )
            )
        }

        val weekly = analyticsEngine.computeWeekly(sessionsChronological, goal, zoneId)
        val monthly = analyticsEngine.computeMonthly(sessionsChronological, goal, zoneId)
        val recs = mutableListOf<CoachRecommendation>()

        if (sessionsChronological.size >= 4 && monthly.bedtimeDriftMinutes >= 20) {
            recs.add(
                CoachRecommendation(
                    id = "bedtime_drift_late",
                    title = "Bedtime shifted ${monthly.bedtimeDriftMinutes}m later",
                    rationale = "Comparing the first and second half of your recent history shows your last phone interaction moving later into the evening.",
                    actionStep = "Enable a ${goal.windDownMinutesBeforeBed}-minute wind-down reminder and aim to pull bedtime earlier by 15 minutes over the next 3 nights.",
                    category = CoachCategory.SCHEDULE_DRIFT,
                    baselineMetricMinutes = monthly.bedtimeDriftMinutes
                )
            )
        }

        val targetDiff = weekly.avgSleepMinutes - goal.targetSleepMinutes
        if (targetDiff <= -25) {
            recs.add(
                CoachRecommendation(
                    id = "duration_below_target",
                    title = "Averaging ${TimeUtils.formatDuration(abs(targetDiff))} below your sleep target",
                    rationale = "Your 7-day average is ${TimeUtils.formatDuration(weekly.avgSleepMinutes)} against a ${TimeUtils.formatDuration(goal.targetSleepMinutes)} goal (accumulated weekly deficit: ${TimeUtils.formatDuration(weekly.accumulatedSleepDebtMinutes)}).",
                    actionStep = "Protect your wind-down boundary on weekdays or adjust your sleep goal if your schedule realistically requires a different target.",
                    category = CoachCategory.SLEEP_DURATION,
                    baselineMetricMinutes = weekly.avgSleepMinutes
                )
            )
        }

        val recentInterruptions = sessionsChronological.takeLast(7).map { it.interruptions.size }.average()
        if (recentInterruptions >= 1.5) {
            recs.add(
                CoachRecommendation(
                    id = "nighttime_unlocks_high",
                    title = "Nighttime phone activity is elevated (${"%.1f".format(recentInterruptions)}/night)",
                    rationale = "Frequent screen unlocks during your sleep window fragment rest and make it harder to fall back asleep.",
                    actionStep = "Place your phone out of arm's reach or enable Android Bedtime Mode / Do Not Disturb after ${TimeUtils.formatMinuteOfDay(goal.weekdayBedtimeMinuteOfDay)}.",
                    category = CoachCategory.NIGHTTIME_PHONE,
                    baselineMetricMinutes = (recentInterruptions * 10).roundToInt()
                )
            )
        }

        if (sessionsChronological.size >= 4 && weekly.wakeConsistencyStdMin <= 25) {
            recs.add(
                CoachRecommendation(
                    id = "wake_consistency_strong",
                    title = "Wake-up time is steady (±${weekly.wakeConsistencyStdMin}m)",
                    rationale = "Consistent morning wake times anchor your circadian rhythm and stabilize bedtime naturally.",
                    actionStep = "Keep anchoring your wake-up window near ${weekly.avgWakeMinuteOfDay?.let { TimeUtils.formatMinuteOfDay(it) } ?: TimeUtils.formatMinuteOfDay(goal.weekdayWakeMinuteOfDay)} even on weekends.",
                    category = CoachCategory.CONSISTENCY
                )
            )
        }

        val recentJournals = journals.filter { !it.skipped }.takeLast(5)
        if (recentJournals.size >= 3) {
            val avgRested = recentJournals.map { it.restedRating }.average()
            if (avgRested <= 2.4 && weekly.avgSleepMinutes >= goal.targetSleepMinutes - 20) {
                recs.add(
                    CoachRecommendation(
                        id = "subjective_mismatch",
                        title = "Low morning restedness despite adequate hours",
                        rationale = "Your journal averages ${"%.1f".format(avgRested)}/5 restedness while estimated duration is ${TimeUtils.formatDuration(weekly.avgSleepMinutes)}.",
                        actionStep = "Log room temperature/light in your environment journal and review nighttime interruptions. SleepMind does not diagnose medical conditions; consult a clinician if unrefreshing sleep persists.",
                        category = CoachCategory.SUBJECTIVE_SYNC
                    )
                )
            }
        }

        if (recs.isEmpty()) {
            recs.add(
                CoachRecommendation(
                    id = "steady_progress",
                    title = "Sleep routine is tracking close to target",
                    rationale = "Your 7-day average (${TimeUtils.formatDuration(weekly.avgSleepMinutes)}) and nighttime interruptions are within healthy habit bounds.",
                    actionStep = "Maintain your current wind-down timing and log quick morning check-ins to track subjective energy.",
                    category = CoachCategory.CONSISTENCY
                )
            )
        }

        return recs
    }

    fun buildDailyReport(
        latest: SleepSession,
        history: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): DailySleepReport {
        val daily = analyticsEngine.computeDaily(latest, history, goal, zoneId)
        val delta = latest.estimatedSleepMinutes - goal.targetSleepMinutes
        val headline = when {
            delta >= 0 -> "Met your sleep goal (${TimeUtils.formatDuration(latest.estimatedSleepMinutes)})"
            delta >= -30 -> "Close to goal (${TimeUtils.formatDuration(abs(delta))} short)"
            else -> "Short night (${TimeUtils.formatDuration(abs(delta))} below target)"
        }
        val summary = "Estimated ${TimeUtils.formatClockTime(latest.bedtimeEpochMs, zoneId)} → " +
            "${TimeUtils.formatClockTime(latest.wakeUpEpochMs, zoneId)} " +
            "(confidence ${latest.confidenceScore}%, ${latest.interruptions.size} nighttime interruption(s))."
        return DailySleepReport(latest.dateIso, headline, summary, daily.score.totalScore)
    }

    fun buildWeeklyReview(
        sessionsChronological: List<SleepSession>,
        goal: SleepGoalConfig,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WeeklySleepReview {
        val weekly = analyticsEngine.computeWeekly(sessionsChronological, goal, zoneId)
        if (weekly.nightsTracked == 0) {
            return WeeklySleepReview(
                headline = "No weekly data yet",
                highlights = listOf("Once SleepMind tracks a few nights, your weekly review will summarize trends here."),
                focusForNextWeek = "Complete permission setup and keep passive tracking active."
            )
        }
        val highlights = mutableListOf<String>()
        highlights.add("Average sleep: ${TimeUtils.formatDuration(weekly.avgSleepMinutes)} across ${weekly.nightsTracked} tracked night(s).")
        weekly.avgBedtimeMinuteOfDay?.let {
            highlights.add("Average bedtime: ${TimeUtils.formatMinuteOfDay(it)} (±${weekly.bedtimeConsistencyStdMin}m).")
        }
        weekly.avgWakeMinuteOfDay?.let {
            highlights.add("Average wake-up: ${TimeUtils.formatMinuteOfDay(it)} (±${weekly.wakeConsistencyStdMin}m).")
        }
        weekly.weekOverWeekDeltaMinutes?.let {
            highlights.add("Week-over-week change: ${TimeUtils.formatSignedMinutes(it)} per night.")
        }
        val focus = if (weekly.accumulatedSleepDebtMinutes >= 120) {
            "Recover ${TimeUtils.formatDuration(weekly.accumulatedSleepDebtMinutes)} estimated weekly deficit by protecting bedtime 20–30 minutes earlier."
        } else {
            "Keep your bedtime and wake-up timing consistent within ±30 minutes."
        }
        return WeeklySleepReview(
            headline = "${TimeUtils.formatDuration(weekly.avgSleepMinutes)} avg sleep this week",
            highlights = highlights,
            focusForNextWeek = focus
        )
    }

    fun evaluateRecommendationOutcome(
        baselineSleepMinutes: Int,
        subsequentSessions: List<SleepSession>
    ): String? {
        if (subsequentSessions.size < 3) return null
        val afterAvg = subsequentSessions.map { it.estimatedSleepMinutes }.average().roundToInt()
        val delta = afterAvg - baselineSleepMinutes
        return when {
            delta >= 15 -> "Improved: average sleep rose by +${delta}m after this recommendation."
            delta <= -15 -> "Declined: average sleep dropped by ${delta}m; consider adjusting your wind-down habit."
            else -> "Stable: average sleep changed by ${TimeUtils.formatSignedMinutes(delta)}."
        }
    }

    fun requestOptionalLlmCoaching(
        goal: SleepGoalConfig,
        weeklyReview: WeeklySleepReview,
        recommendations: List<CoachRecommendation>
    ): Result<String> {
        if (goal.llmApiKey.isBlank() || goal.llmApiBaseUrl.isBlank()) {
            return Result.failure(IllegalStateException("Optional LLM API not configured; using built-in offline coach."))
        }
        return runCatching {
            val endpoint = goal.llmApiBaseUrl.trimEnd('/') + "/chat/completions"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${goal.llmApiKey.trim()}")
            }
            val summaryPrompt = buildString {
                append("You are SleepMind Coach. Give a concise, evidence-grounded 3-bullet sleep coaching note. ")
                append("Never diagnose medical conditions or fabricate sleep stages. ")
                append("Weekly review: ").append(weeklyReview.headline).append(". ")
                append(weeklyReview.highlights.joinToString(" ")).append(" ")
                append("Patterns: ").append(recommendations.joinToString("; ") { "${it.title}: ${it.rationale}" })
            }.replace("\"", "'")

            val modelName = goal.llmModel.ifBlank { "gpt-4o-mini" }
            val body = "{\"model\":\"$modelName\",\"messages\":[{\"role\":\"user\",\"content\":\"$summaryPrompt\"}],\"max_tokens\":220}"
            OutputStreamWriter(conn.outputStream).use { it.write(body) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("LLM HTTP $code: $text")
            val marker = "\"content\":\""
            val start = text.indexOf(marker)
            if (start >= 0) {
                val contentStart = start + marker.length
                val end = text.indexOf("\"", contentStart)
                if (end > contentStart) {
                    text.substring(contentStart, end).replace("\\n", "\n")
                } else text
            } else text
        }
    }
}
