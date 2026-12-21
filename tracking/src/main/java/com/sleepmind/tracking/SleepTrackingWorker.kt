package com.sleepmind.tracking

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sleepmind.core.model.SleepSource
import com.sleepmind.database.prefs.SleepPreferencesRepository
import com.sleepmind.database.repository.SleepRepository
import com.sleepmind.engine.NapDetector
import com.sleepmind.engine.SleepEstimationEngine
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.ZoneId

@HiltWorker
class SleepTrackingWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val collector: UsageStatsCollector,
    private val repository: SleepRepository,
    private val prefs: SleepPreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    private val estimationEngine = SleepEstimationEngine()
    private val napDetector = NapDetector()

    override suspend fun doWork(): Result {
        val goal = prefs.getGoalConfig()
        val now = System.currentTimeMillis()
        val lookbackStart = now - 48 * 3_600_000L

        val outcome = collector.collectEvents(
            startEpochMs = lookbackStart,
            endEpochMs = now,
            includeAppCategorySignals = goal.collectAppCategorySignals
        )
        if (outcome.events.isNotEmpty()) {
            repository.insertPhoneEvents(outcome.events)
        }

        // Run estimation for today and yesterday if not already manually corrected
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val calibration = prefs.getCalibrationProfile()
        val allHistory = repository.getAllSessionsChronological()
        val allEvents = repository.getPhoneEventsBetween(now - 72 * 3_600_000L, now)

        for (dayOffset in listOf(1L, 0L)) {
            val targetDate = today.minusDays(dayOffset)
            val existing = allHistory.firstOrNull { it.dateIso == targetDate.toString() }
            if (existing != null && (existing.isUserCorrected || existing.source == SleepSource.HEALTH_CONNECT_WEARABLE)) {
                continue
            }
            val result = estimationEngine.estimateForWakeDate(
                SleepEstimationEngine.EstimationInput(
                    wakeDate = targetDate,
                    zoneId = zone,
                    events = allEvents,
                    historicalSessions = allHistory.filter { it.dateIso < targetDate.toString() },
                    calibration = calibration,
                    goal = goal
                )
            )
            result.session?.let { estimated ->
                repository.saveSession(estimated)
            }
        }

        // Detect possible daytime naps for today
        val possibleNaps = napDetector.detectPossibleNaps(today, zone, allEvents)
        for (nap in possibleNaps) {
            repository.saveNap(nap)
        }

        return Result.success()
    }
}
