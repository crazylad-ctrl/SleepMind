package com.sleepmind.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.sleepmind.core.model.SmartAlarmConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

data class AlarmScheduleResult(
    val scheduledEpochMs: Long?,
    val usedExactAlarm: Boolean,
    val message: String
)

@Singleton
class SmartAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun scheduleAlarm(alarm: SmartAlarmConfig): AlarmScheduleResult {
        if (!alarm.enabled) {
            cancelAlarm(alarm.id)
            return AlarmScheduleResult(null, false, "Alarm disabled.")
        }

        val triggerMs = computeNextTriggerEpochMs(alarm)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SmartAlarmReceiver::class.java).apply {
            action = SmartAlarmReceiver.ACTION_TRIGGER
            putExtra(SmartAlarmReceiver.EXTRA_ALARM_ID, alarm.id)
            putExtra(SmartAlarmReceiver.EXTRA_LABEL, alarm.label)
            putExtra(SmartAlarmReceiver.EXTRA_GRADUAL_SEC, alarm.gradualVolumeSeconds)
            putExtra(SmartAlarmReceiver.EXTRA_SNOOZE_MIN, alarm.snoozeMinutes)
            putExtra(SmartAlarmReceiver.EXTRA_VIBRATE, alarm.vibrate)
            putExtra(SmartAlarmReceiver.EXTRA_SCHEDULED_MS, triggerMs)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarm.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        return if (canExact) {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMs, pi), pi)
            AlarmScheduleResult(triggerMs, true, "Exact gentle alarm scheduled.")
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            AlarmScheduleResult(
                triggerMs,
                false,
                "Scheduled with inexact timing (grant Exact Alarm permission in Settings for precision)."
            )
        }
    }

    fun cancelAlarm(alarmId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, SmartAlarmReceiver::class.java).apply {
            action = SmartAlarmReceiver.ACTION_TRIGGER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun computeNextTriggerEpochMs(alarm: SmartAlarmConfig, now: ZonedDateTime = ZonedDateTime.now()): Long {
        var candidate = now.withHour(alarm.hour).withMinute(alarm.minute).withSecond(0).withNano(0)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }
        if (alarm.daysOfWeekMask == 0) {
            return candidate.toInstant().toEpochMilli()
        }
        for (i in 0 until 7) {
            val bit = dayOfWeekToBit(candidate.dayOfWeek)
            if ((alarm.daysOfWeekMask and (1 shl bit)) != 0) {
                return candidate.toInstant().toEpochMilli()
            }
            candidate = candidate.plusDays(1)
        }
        return candidate.toInstant().toEpochMilli()
    }

    private fun dayOfWeekToBit(day: DayOfWeek): Int = when (day) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }
}
