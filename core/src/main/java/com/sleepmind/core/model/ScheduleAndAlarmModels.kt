package com.sleepmind.core.model

enum class AppThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
    BRAUN
}

data class SleepGoalConfig(
    val targetSleepMinutes: Int = 480,
    val weekdayBedtimeMinuteOfDay: Int = 23 * 60,
    val weekdayWakeMinuteOfDay: Int = 7 * 60,
    val weekendBedtimeMinuteOfDay: Int = 23 * 60 + 45,
    val weekendWakeMinuteOfDay: Int = 8 * 60,
    val windDownMinutesBeforeBed: Int = 30,
    val bedtimeReminderEnabled: Boolean = true,
    val windDownReminderEnabled: Boolean = true,
    val morningReportEnabled: Boolean = true,
    val weeklyReviewEnabled: Boolean = true,
    val collectAppCategorySignals: Boolean = false,
    val passiveTrackingConsentGranted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val llmApiBaseUrl: String = "",
    val llmApiKey: String = "",
    val llmModel: String = "gpt-4o-mini"
)

data class SmartAlarmConfig(
    val id: Long = 0L,
    val label: String = "Gentle Wake",
    val hour: Int = 7,
    val minute: Int = 0,
    val enabled: Boolean = false,
    val daysOfWeekMask: Int = 0b0111110, // Mon-Fri bitmask (Sun=bit0..Sat=bit6)
    val gradualVolumeSeconds: Int = 45,
    val snoozeMinutes: Int = 9,
    val vibrate: Boolean = true,
    val ringtoneUri: String? = null
)

data class AlarmHistoryEntry(
    val id: Long = 0L,
    val alarmId: Long,
    val label: String,
    val scheduledEpochMs: Long,
    val triggeredEpochMs: Long,
    val dismissedEpochMs: Long? = null,
    val snoozeCount: Int = 0,
    val usedExactAlarm: Boolean = true
)

data class CalibrationProfile(
    val estimatedSleepOnsetLatencyMinutes: Int = 18,
    val bedtimeBiasMinutes: Int = 0,
    val wakeBiasMinutes: Int = 0,
    val minAwakeningDurationMs: Long = 90_000L,
    val shortUnlockThresholdMs: Long = 20_000L,
    val accidentalUnlockCount: Int = 0,
    val genuineAwakeningCount: Int = 0,
    val correctionCount: Int = 0,
    val lastUpdatedEpochMs: Long = 0L
)
