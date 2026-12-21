package com.sleepmind.database.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sleepmind.core.model.AppThemeMode
import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.SleepGoalConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sleepMindDataStore: DataStore<Preferences> by preferencesDataStore(name = "sleepmind_prefs")

class SleepPreferencesRepository(private val context: Context) {

    private object Keys {
        val TARGET_SLEEP_MIN = intPreferencesKey("target_sleep_min")
        val WEEKDAY_BED_MIN = intPreferencesKey("weekday_bed_min")
        val WEEKDAY_WAKE_MIN = intPreferencesKey("weekday_wake_min")
        val WEEKEND_BED_MIN = intPreferencesKey("weekend_bed_min")
        val WEEKEND_WAKE_MIN = intPreferencesKey("weekend_wake_min")
        val WIND_DOWN_MIN = intPreferencesKey("wind_down_min")
        val BEDTIME_REMINDER = booleanPreferencesKey("bedtime_reminder")
        val WIND_DOWN_REMINDER = booleanPreferencesKey("wind_down_reminder")
        val MORNING_REPORT = booleanPreferencesKey("morning_report")
        val WEEKLY_REVIEW = booleanPreferencesKey("weekly_review")
        val COLLECT_APP_CATEGORY = booleanPreferencesKey("collect_app_category")
        val TRACKING_CONSENT = booleanPreferencesKey("tracking_consent")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LLM_BASE_URL = stringPreferencesKey("llm_base_url")
        val LLM_API_KEY = stringPreferencesKey("llm_api_key")
        val LLM_MODEL = stringPreferencesKey("llm_model")

        val CAL_ONSET = intPreferencesKey("cal_onset_min")
        val CAL_BED_BIAS = intPreferencesKey("cal_bed_bias")
        val CAL_WAKE_BIAS = intPreferencesKey("cal_wake_bias")
        val CAL_MIN_AWAKE_MS = longPreferencesKey("cal_min_awake_ms")
        val CAL_SHORT_UNLOCK_MS = longPreferencesKey("cal_short_unlock_ms")
        val CAL_ACCIDENTAL = intPreferencesKey("cal_accidental_cnt")
        val CAL_GENUINE = intPreferencesKey("cal_genuine_cnt")
        val CAL_CORRECTIONS = intPreferencesKey("cal_corrections_cnt")
        val CAL_UPDATED = longPreferencesKey("cal_updated_ms")
        val LAST_HC_SYNC = longPreferencesKey("last_hc_sync_ms")
    }

    val goalConfigFlow: Flow<SleepGoalConfig> = context.sleepMindDataStore.data.map { p ->
        SleepGoalConfig(
            targetSleepMinutes = p[Keys.TARGET_SLEEP_MIN] ?: 480,
            weekdayBedtimeMinuteOfDay = p[Keys.WEEKDAY_BED_MIN] ?: (23 * 60),
            weekdayWakeMinuteOfDay = p[Keys.WEEKDAY_WAKE_MIN] ?: (7 * 60),
            weekendBedtimeMinuteOfDay = p[Keys.WEEKEND_BED_MIN] ?: (23 * 60 + 45),
            weekendWakeMinuteOfDay = p[Keys.WEEKEND_WAKE_MIN] ?: (8 * 60),
            windDownMinutesBeforeBed = p[Keys.WIND_DOWN_MIN] ?: 30,
            bedtimeReminderEnabled = p[Keys.BEDTIME_REMINDER] ?: true,
            windDownReminderEnabled = p[Keys.WIND_DOWN_REMINDER] ?: true,
            morningReportEnabled = p[Keys.MORNING_REPORT] ?: true,
            weeklyReviewEnabled = p[Keys.WEEKLY_REVIEW] ?: true,
            collectAppCategorySignals = p[Keys.COLLECT_APP_CATEGORY] ?: false,
            passiveTrackingConsentGranted = p[Keys.TRACKING_CONSENT] ?: false,
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME_MODE] ?: "DARK") }.getOrDefault(AppThemeMode.DARK),
            llmApiBaseUrl = p[Keys.LLM_BASE_URL] ?: "",
            llmApiKey = p[Keys.LLM_API_KEY] ?: "",
            llmModel = p[Keys.LLM_MODEL] ?: "gpt-4o-mini"
        )
    }

    val calibrationFlow: Flow<CalibrationProfile> = context.sleepMindDataStore.data.map { p ->
        CalibrationProfile(
            estimatedSleepOnsetLatencyMinutes = p[Keys.CAL_ONSET] ?: 18,
            bedtimeBiasMinutes = p[Keys.CAL_BED_BIAS] ?: 0,
            wakeBiasMinutes = p[Keys.CAL_WAKE_BIAS] ?: 0,
            minAwakeningDurationMs = p[Keys.CAL_MIN_AWAKE_MS] ?: 90_000L,
            shortUnlockThresholdMs = p[Keys.CAL_SHORT_UNLOCK_MS] ?: 20_000L,
            accidentalUnlockCount = p[Keys.CAL_ACCIDENTAL] ?: 0,
            genuineAwakeningCount = p[Keys.CAL_GENUINE] ?: 0,
            correctionCount = p[Keys.CAL_CORRECTIONS] ?: 0,
            lastUpdatedEpochMs = p[Keys.CAL_UPDATED] ?: 0L
        )
    }

    val lastHealthConnectSyncFlow: Flow<Long?> = context.sleepMindDataStore.data.map { it[Keys.LAST_HC_SYNC] }

    suspend fun getGoalConfig(): SleepGoalConfig = goalConfigFlow.first()
    suspend fun getCalibrationProfile(): CalibrationProfile = calibrationFlow.first()

    suspend fun updateGoalConfig(config: SleepGoalConfig) {
        context.sleepMindDataStore.edit { p ->
            p[Keys.TARGET_SLEEP_MIN] = config.targetSleepMinutes
            p[Keys.WEEKDAY_BED_MIN] = config.weekdayBedtimeMinuteOfDay
            p[Keys.WEEKDAY_WAKE_MIN] = config.weekdayWakeMinuteOfDay
            p[Keys.WEEKEND_BED_MIN] = config.weekendBedtimeMinuteOfDay
            p[Keys.WEEKEND_WAKE_MIN] = config.weekendWakeMinuteOfDay
            p[Keys.WIND_DOWN_MIN] = config.windDownMinutesBeforeBed
            p[Keys.BEDTIME_REMINDER] = config.bedtimeReminderEnabled
            p[Keys.WIND_DOWN_REMINDER] = config.windDownReminderEnabled
            p[Keys.MORNING_REPORT] = config.morningReportEnabled
            p[Keys.WEEKLY_REVIEW] = config.weeklyReviewEnabled
            p[Keys.COLLECT_APP_CATEGORY] = config.collectAppCategorySignals
            p[Keys.TRACKING_CONSENT] = config.passiveTrackingConsentGranted
            p[Keys.THEME_MODE] = config.themeMode.name
            p[Keys.LLM_BASE_URL] = config.llmApiBaseUrl
            p[Keys.LLM_API_KEY] = config.llmApiKey
            p[Keys.LLM_MODEL] = config.llmModel
        }
    }

    suspend fun updateCalibration(profile: CalibrationProfile) {
        context.sleepMindDataStore.edit { p ->
            p[Keys.CAL_ONSET] = profile.estimatedSleepOnsetLatencyMinutes
            p[Keys.CAL_BED_BIAS] = profile.bedtimeBiasMinutes
            p[Keys.CAL_WAKE_BIAS] = profile.wakeBiasMinutes
            p[Keys.CAL_MIN_AWAKE_MS] = profile.minAwakeningDurationMs
            p[Keys.CAL_SHORT_UNLOCK_MS] = profile.shortUnlockThresholdMs
            p[Keys.CAL_ACCIDENTAL] = profile.accidentalUnlockCount
            p[Keys.CAL_GENUINE] = profile.genuineAwakeningCount
            p[Keys.CAL_CORRECTIONS] = profile.correctionCount
            p[Keys.CAL_UPDATED] = profile.lastUpdatedEpochMs
        }
    }

    suspend fun recordHealthConnectSync(epochMs: Long) {
        context.sleepMindDataStore.edit { p -> p[Keys.LAST_HC_SYNC] = epochMs }
    }

    suspend fun clearAllPreferences() {
        context.sleepMindDataStore.edit { it.clear() }
    }
}
