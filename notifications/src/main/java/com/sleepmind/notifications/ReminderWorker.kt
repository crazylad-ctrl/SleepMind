package com.sleepmind.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.database.prefs.SleepPreferencesRepository
import com.sleepmind.database.repository.SleepRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val prefs: SleepPreferencesRepository,
    private val repository: SleepRepository,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val goal = prefs.getGoalConfig()
        val now = ZonedDateTime.now()
        val nowMin = now.hour * 60 + now.minute
        val isWeekend = now.dayOfWeek == DayOfWeek.FRIDAY || now.dayOfWeek == DayOfWeek.SATURDAY
        val bedTarget = if (isWeekend) goal.weekendBedtimeMinuteOfDay else goal.weekdayBedtimeMinuteOfDay
        val windDownTarget = ((bedTarget - goal.windDownMinutesBeforeBed) % 1440 + 1440) % 1440

        if (goal.windDownReminderEnabled && abs(TimeUtils.circularDeltaMinutes(nowMin, windDownTarget)) <= 15) {
            notificationHelper.postNotification(
                NotificationHelper.CHANNEL_REMINDERS,
                NotificationHelper.ID_WIND_DOWN,
                "Time to wind down",
                "Your target bedtime is ${TimeUtils.formatMinuteOfDay(bedTarget)}. Dim your screen and step away from stimulating apps."
            )
        } else if (goal.bedtimeReminderEnabled && abs(TimeUtils.circularDeltaMinutes(nowMin, bedTarget)) <= 15) {
            notificationHelper.postNotification(
                NotificationHelper.CHANNEL_REMINDERS,
                NotificationHelper.ID_BEDTIME,
                "Bedtime reminder",
                "Aiming for ${TimeUtils.formatDuration(goal.targetSleepMinutes)} tonight. SleepMind will estimate your sleep automatically."
            )
        } else if (goal.morningReportEnabled && now.toLocalTime().hour == 8 && now.minute < 30) {
            val latest = repository.getAllSessionsChronological().lastOrNull()
            if (latest != null) {
                notificationHelper.postNotification(
                    NotificationHelper.CHANNEL_REPORTS,
                    NotificationHelper.ID_MORNING_REPORT,
                    "Morning Sleep Summary Ready",
                    "Estimated ${TimeUtils.formatDuration(latest.estimatedSleepMinutes)} (${latest.confidenceScore}% confidence). Tap to review or log your 30-second journal."
                )
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "sleepmind_reminders_periodic"
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }
}
