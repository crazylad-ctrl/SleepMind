package com.sleepmind.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sleepmind.analytics.AiSleepCoachEngine
import com.sleepmind.analytics.CoachRecommendation
import com.sleepmind.analytics.DailySleepMetrics
import com.sleepmind.analytics.DailySleepReport
import com.sleepmind.analytics.MonthlySleepMetrics
import com.sleepmind.analytics.PhoneSleepCorrelationAnalyzer
import com.sleepmind.analytics.PhoneSleepCorrelationReport
import com.sleepmind.analytics.SleepAnalyticsEngine
import com.sleepmind.analytics.SmartBedtimeRecommendation
import com.sleepmind.analytics.WeeklySleepMetrics
import com.sleepmind.analytics.WeeklySleepReview
import com.sleepmind.core.model.AlarmHistoryEntry
import com.sleepmind.core.model.CalibrationProfile
import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.HealthSyncState
import com.sleepmind.core.model.HealthVitalsSnapshot
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.NapRecord
import com.sleepmind.core.model.NapSource
import com.sleepmind.core.model.SleepEnvironmentEntry
import com.sleepmind.core.model.SleepGoalConfig
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import com.sleepmind.core.model.SmartAlarmConfig
import com.sleepmind.database.backup.DatabaseBackupManager
import com.sleepmind.database.prefs.SleepPreferencesRepository
import com.sleepmind.database.repository.SleepRepository
import com.sleepmind.engine.CalibrationFeedbackEngine
import com.sleepmind.healthconnect.HealthConnectAvailability
import com.sleepmind.healthconnect.HealthConnectManager
import com.sleepmind.notifications.SmartAlarmScheduler
import com.sleepmind.tracking.DeviceCompatibilityHelper
import com.sleepmind.tracking.DeviceEnvironmentInfo
import com.sleepmind.tracking.TrackingScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class SleepMindUiState(
    val sessionsDescending: List<SleepSession> = emptyList(),
    val latestSession: SleepSession? = null,
    val latestDailyMetrics: DailySleepMetrics? = null,
    val weeklyMetrics: WeeklySleepMetrics = WeeklySleepMetrics(0, 0, null, null, null, null, 0, 0, null, 0, 0),
    val monthlyMetrics: MonthlySleepMetrics = MonthlySleepMetrics(0, 0, 0, 0, 0, 0, ""),
    val correlationReport: PhoneSleepCorrelationReport = PhoneSleepCorrelationReport(0, emptyList(), null, null, 0.0, 0.0, ""),
    val recommendations: List<CoachRecommendation> = emptyList(),
    val dailyReport: DailySleepReport? = null,
    val weeklyReview: WeeklySleepReview = WeeklySleepReview("", emptyList(), ""),
    val smartWeekdayBedtime: SmartBedtimeRecommendation? = null,
    val smartWeekendBedtime: SmartBedtimeRecommendation? = null,
    val journals: List<SleepJournalEntry> = emptyList(),
    val environments: List<SleepEnvironmentEntry> = emptyList(),
    val naps: List<NapRecord> = emptyList(),
    val vitals: List<HealthVitalsSnapshot> = emptyList(),
    val alarms: List<SmartAlarmConfig> = emptyList(),
    val alarmHistory: List<AlarmHistoryEntry> = emptyList(),
    val goalConfig: SleepGoalConfig = SleepGoalConfig(),
    val calibrationProfile: CalibrationProfile = CalibrationProfile(),
    val healthSyncState: HealthSyncState = HealthSyncState(),
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val deviceInfo: DeviceEnvironmentInfo? = null,
    val trackedEventsCount: Int = 0,
    val optionalLlmResponse: String? = null,
    val statusBanner: String? = null
)

@HiltViewModel
class SleepMindViewModel @Inject constructor(
    private val repository: SleepRepository,
    private val prefs: SleepPreferencesRepository,
    private val trackingScheduler: TrackingScheduler,
    val compatHelper: DeviceCompatibilityHelper,
    val healthConnectManager: HealthConnectManager,
    private val alarmScheduler: SmartAlarmScheduler,
    private val backupManager: DatabaseBackupManager
) : ViewModel() {

    private val analyticsEngine = SleepAnalyticsEngine()
    private val correlationAnalyzer = PhoneSleepCorrelationAnalyzer()
    private val coachEngine = AiSleepCoachEngine(analyticsEngine)
    private val feedbackEngine = CalibrationFeedbackEngine()

    private val _deviceInfo = MutableStateFlow(compatHelper.inspectEnvironment())
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _llmResponse = MutableStateFlow<String?>(null)

    private val coreDataFlow = combine(
        repository.observeAllSessions(),
        repository.observeJournals(),
        repository.observeEnvironments(),
        repository.observeNaps(),
        repository.observeHealthVitals()
    ) { sessions, journals, envs, naps, vitals ->
        CoreBundle(sessions, journals, envs, naps, vitals)
    }

    private val configAndSystemFlow = combine(
        prefs.goalConfigFlow,
        prefs.calibrationFlow,
        healthConnectManager.syncState,
        repository.observeAlarms(),
        repository.observeAlarmHistory()
    ) { goal, cal, hcState, alarms, alarmHistory ->
        SystemBundle(goal, cal, hcState, alarms, alarmHistory)
    }

    val uiState: StateFlow<SleepMindUiState> = combine(
        coreDataFlow,
        configAndSystemFlow,
        repository.observeEventCount(),
        _deviceInfo,
        combine(_statusBanner, _llmResponse) { b, l -> b to l }
    ) { core, sys, eventCount, devInfo, (banner, llm) ->
        val zone = ZoneId.systemDefault()
        val chrono = core.sessions.sortedBy { it.dateIso }
        val latest = chrono.lastOrNull()
        val daily = latest?.let { analyticsEngine.computeDaily(it, chrono, sys.goal, zone) }
        val weekly = analyticsEngine.computeWeekly(chrono, sys.goal, zone)
        val monthly = analyticsEngine.computeMonthly(chrono, sys.goal, zone)
        val corr = correlationAnalyzer.analyze(chrono, emptyList(), zone)
        val recs = coachEngine.generateRecommendations(chrono, core.journals, sys.goal, zone)
        val dailyRep = latest?.let { coachEngine.buildDailyReport(it, chrono, sys.goal, zone) }
        val weeklyRev = coachEngine.buildWeeklyReview(chrono, sys.goal, zone)
        val smartWk = analyticsEngine.recommendSmartBedtime(chrono, sys.goal, false, zone)
        val smartWe = analyticsEngine.recommendSmartBedtime(chrono, sys.goal, true, zone)

        SleepMindUiState(
            sessionsDescending = core.sessions,
            latestSession = latest,
            latestDailyMetrics = daily,
            weeklyMetrics = weekly,
            monthlyMetrics = monthly,
            correlationReport = corr,
            recommendations = recs,
            dailyReport = dailyRep,
            weeklyReview = weeklyRev,
            smartWeekdayBedtime = smartWk,
            smartWeekendBedtime = smartWe,
            journals = core.journals,
            environments = core.envs,
            naps = core.naps,
            vitals = core.vitals,
            alarms = sys.alarms,
            alarmHistory = sys.alarmHistory,
            goalConfig = sys.goal,
            calibrationProfile = sys.calibration,
            healthSyncState = sys.hcState,
            healthConnectAvailability = healthConnectManager.checkAvailability(),
            deviceInfo = devInfo,
            trackedEventsCount = eventCount,
            optionalLlmResponse = llm,
            statusBanner = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SleepMindUiState())

    fun refreshDeviceEnvironment() {
        _deviceInfo.value = compatHelper.inspectEnvironment()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun grantConsentAndStartTracking() {
        viewModelScope.launch {
            val current = prefs.getGoalConfig()
            prefs.updateGoalConfig(current.copy(passiveTrackingConsentGranted = true))
            trackingScheduler.schedulePeriodicTracking()
            trackingScheduler.registerRuntimeScreenReceiver()
            trackingScheduler.triggerImmediateAnalysis()
            _statusBanner.value = "Passive sleep tracking activated. SleepMind will analyze overnight phone activity automatically."
        }
    }

    fun triggerAnalysisNow() {
        trackingScheduler.triggerImmediateAnalysis()
        _statusBanner.value = "Running passive phone activity analysis..."
    }

    fun syncHealthConnectNow() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { healthConnectManager.syncAll(14) }
            _statusBanner.value = when {
                res.lastErrorMessage != null -> "Health Connect: ${res.lastErrorMessage}"
                else -> "Health Connect synced (imported ${res.importedSessionsCount}, exported ${res.exportedSessionsCount}, reconciled ${res.conflictsResolvedCount})."
            }
        }
    }

    fun saveManualSleepEntry(dateIso: String, bedtimeMs: Long, wakeUpMs: Long, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val durationMin = ((wakeUpMs - bedtimeMs) / 60_000L).toInt().coerceAtLeast(30)
            val session = SleepSession(
                dateIso = dateIso,
                bedtimeEpochMs = bedtimeMs,
                estimatedSleepOnsetEpochMs = bedtimeMs + 15 * 60_000L,
                wakeUpEpochMs = wakeUpMs,
                lastNightInteractionEpochMs = bedtimeMs,
                firstMorningInteractionEpochMs = wakeUpMs,
                timeInBedMinutes = durationMin,
                estimatedSleepMinutes = (durationMin - 15).coerceAtLeast(30),
                confidenceScore = 95,
                confidenceLevel = ConfidenceLevel.HIGH,
                uncertaintyMinutes = 5,
                supportingEvidence = listOf("Manually logged by you."),
                source = SleepSource.MANUAL_ENTRY,
                isUserCorrected = true,
                timezoneId = ZoneId.systemDefault().id,
                note = note
            )
            repository.saveSession(session)
            _statusBanner.value = "Saved manual sleep record for $dateIso."
        }
    }

    fun applyManualCorrection(session: SleepSession, newBedMs: Long, newWakeMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = prefs.getCalibrationProfile()
            val (corrected, updatedProfile) = feedbackEngine.applyManualCorrection(
                original = session,
                correctedBedtimeMs = newBedMs,
                correctedWakeUpMs = newWakeMs,
                profile = profile
            )
            repository.saveSession(corrected)
            prefs.updateCalibration(updatedProfile)
            _statusBanner.value = "Sleep session updated and estimation calibration refined."
        }
    }

    fun classifyInterruption(interruptionId: Long, durationMs: Long, classification: InterruptionClassification) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateInterruptionClassification(interruptionId, classification)
            val profile = prefs.getCalibrationProfile()
            val updated = feedbackEngine.applyInterruptionClassification(classification, durationMs, profile)
            prefs.updateCalibration(updated)
            _statusBanner.value = "Interruption classified as ${classification.name.lowercase().replace('_', ' ')}."
        }
    }

    fun saveMorningJournal(entry: SleepJournalEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveJournal(entry)
            _statusBanner.value = if (entry.skipped) "Morning check-in skipped for today." else "Morning journal saved."
        }
    }

    fun saveEnvironment(entry: SleepEnvironmentEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveEnvironment(entry)
            _statusBanner.value = "Sleep environment logged for ${entry.dateIso}."
        }
    }

    fun addManualNap(startMs: Long, endMs: Long, note: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dur = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(10)
            repository.saveNap(
                NapRecord(
                    dateIso = LocalDate.now().toString(),
                    startEpochMs = startMs,
                    endEpochMs = endMs,
                    durationMinutes = dur,
                    source = NapSource.MANUAL,
                    confidenceScore = 100,
                    confirmed = true,
                    note = note
                )
            )
            _statusBanner.value = "Nap logged (${dur}m)."
        }
    }

    fun confirmNap(nap: NapRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveNap(nap.copy(confirmed = true))
        }
    }

    fun deleteNap(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteNap(id) }
    }

    fun updateGoalConfig(config: SleepGoalConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.updateGoalConfig(config)
            _statusBanner.value = "Sleep schedule & preferences updated."
        }
    }

    fun saveAndScheduleAlarm(alarm: SmartAlarmConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = repository.saveAlarm(alarm)
            val saved = alarm.copy(id = if (alarm.id == 0L) id else alarm.id)
            val res = alarmScheduler.scheduleAlarm(saved)
            _statusBanner.value = res.message
        }
    }

    fun deleteAlarm(alarmId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            alarmScheduler.cancelAlarm(alarmId)
            repository.deleteAlarm(alarmId)
            _statusBanner.value = "Alarm removed."
        }
    }

    fun requestOptionalLlmCoaching() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val result = coachEngine.requestOptionalLlmCoaching(
                goal = state.goalConfig,
                weeklyReview = state.weeklyReview,
                recommendations = state.recommendations
            )
            result.onSuccess {
                _llmResponse.value = it
            }.onFailure {
                _statusBanner.value = it.message ?: "LLM API unavailable; offline coach remains active."
            }
        }
    }

    fun exportFile(format: String, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val file = when (format) {
                "CSV" -> backupManager.exportSessionsCsv(state.sessionsDescending)
                "JSON" -> backupManager.exportSessionsJson(state.sessionsDescending, state.journals)
                else -> backupManager.exportPdfReport(state.sessionsDescending)
            }
            withContext(Dispatchers.Main) { onReady(file) }
            _statusBanner.value = "Exported $format report: ${file.name}"
        }
    }

    fun createLocalBackup(passphrase: String?, onReady: (File) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            backupManager.createLocalDatabaseBackup(passphrase)
                .onSuccess { file ->
                    withContext(Dispatchers.Main) { onReady(file) }
                    _statusBanner.value = "Backup created: ${file.name}"
                }
                .onFailure { _statusBanner.value = "Backup failed: ${it.message}" }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllUserData()
            _llmResponse.value = null
            _statusBanner.value = "All SleepMind local data and preferences permanently deleted."
        }
    }

    private data class CoreBundle(
        val sessions: List<SleepSession>,
        val journals: List<SleepJournalEntry>,
        val envs: List<SleepEnvironmentEntry>,
        val naps: List<NapRecord>,
        val vitals: List<HealthVitalsSnapshot>
    )

    private data class SystemBundle(
        val goal: SleepGoalConfig,
        val calibration: CalibrationProfile,
        val hcState: HealthSyncState,
        val alarms: List<SmartAlarmConfig>,
        val alarmHistory: List<AlarmHistoryEntry>
    )
}
