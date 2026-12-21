package com.sleepmind.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.HealthSyncState
import com.sleepmind.core.model.HealthSyncStatus
import com.sleepmind.core.model.HealthVitalsSnapshot
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import com.sleepmind.core.model.SleepStageSegment
import com.sleepmind.core.model.SleepStageType
import com.sleepmind.database.prefs.SleepPreferencesRepository
import com.sleepmind.database.repository.SleepRepository
import com.sleepmind.engine.HealthConnectReconciler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

@Singleton
class HealthConnectManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: SleepRepository,
    private val prefs: SleepPreferencesRepository
) {
    private val reconciler = HealthConnectReconciler()

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getWritePermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    )

    private val _syncState = MutableStateFlow(
        HealthSyncState(totalRequestedPermissionsCount = requiredPermissions.size)
    )
    val syncState: StateFlow<HealthSyncState> = _syncState.asStateFlow()

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else null
    }

    suspend fun getGrantedPermissions(): Set<String> {
        val client = getClientOrNull() ?: return emptySet()
        return runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
    }

    suspend fun syncAll(daysBack: Long = 14): HealthSyncState {
        val client = getClientOrNull()
        if (client == null) {
            val state = _syncState.value.copy(
                status = HealthSyncStatus.UNAVAILABLE,
                lastErrorMessage = "Health Connect is not installed or needs an update on this device."
            )
            _syncState.value = state
            return state
        }

        val granted = getGrantedPermissions()
        if (granted.isEmpty()) {
            val state = _syncState.value.copy(
                status = HealthSyncStatus.PERMISSION_REQUIRED,
                grantedPermissionsCount = 0,
                totalRequestedPermissionsCount = requiredPermissions.size,
                lastErrorMessage = "Grant Health Connect permissions to sync sleep and vitals."
            )
            _syncState.value = state
            return state
        }

        _syncState.value = _syncState.value.copy(
            status = HealthSyncStatus.SYNCING,
            grantedPermissionsCount = granted.size,
            lastErrorMessage = null
        )

        val end = Instant.now()
        val start = end.minus(daysBack, ChronoUnit.DAYS)
        val range = TimeRangeFilter.between(start, end)
        val zone = ZoneId.systemDefault()

        var importedCount = 0
        var exportedCount = 0
        var conflictsCount = 0
        val errors = mutableListOf<String>()

        // 1. Read Sleep Sessions & Stages (ONLY genuine stages provided by external devices/apps)
        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            runCatching {
                val response = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range))
                val existingLocal = repository.getAllSessionsChronological().associateBy { it.dateIso }

                for (record in response.records) {
                    if (record.metadata.dataOrigin.packageName == context.packageName) continue
                    val startMs = record.startTime.toEpochMilli()
                    val endMs = record.endTime.toEpochMilli()
                    val durationMin = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(1)
                    val wakeDate = record.endTime.atZone(zone).toLocalDate().toString()

                    val mappedStages = record.stages.map { st ->
                        SleepStageSegment(
                            startEpochMs = st.startTime.toEpochMilli(),
                            endEpochMs = st.endTime.toEpochMilli(),
                            stageType = mapStageType(st.stage)
                        )
                    }

                    val sourceType = if (record.metadata.device?.type == Device.TYPE_WATCH ||
                        record.metadata.device?.type == Device.TYPE_RING ||
                        record.metadata.device?.type == Device.TYPE_FITNESS_BAND ||
                        mappedStages.isNotEmpty()
                    ) {
                        SleepSource.HEALTH_CONNECT_WEARABLE
                    } else {
                        SleepSource.HEALTH_CONNECT_APP
                    }

                    val hcSession = SleepSession(
                        dateIso = wakeDate,
                        bedtimeEpochMs = startMs,
                        estimatedSleepOnsetEpochMs = startMs,
                        wakeUpEpochMs = endMs,
                        lastNightInteractionEpochMs = startMs,
                        firstMorningInteractionEpochMs = endMs,
                        timeInBedMinutes = durationMin,
                        estimatedSleepMinutes = durationMin,
                        confidenceScore = if (sourceType == SleepSource.HEALTH_CONNECT_WEARABLE) 95 else 85,
                        confidenceLevel = ConfidenceLevel.HIGH,
                        uncertaintyMinutes = if (sourceType == SleepSource.HEALTH_CONNECT_WEARABLE) 5 else 15,
                        supportingEvidence = listOf("Imported via Health Connect from ${record.metadata.dataOrigin.packageName}."),
                        source = sourceType,
                        sourceAppPackage = record.metadata.dataOrigin.packageName,
                        healthConnectRecordId = record.metadata.id,
                        timezoneId = zone.id,
                        stages = mappedStages
                    )

                    val local = existingLocal[wakeDate]
                    val toSave = if (local != null && local.source == SleepSource.SLEEPMIND_ESTIMATED) {
                        conflictsCount++
                        reconciler.reconcile(local, listOf(hcSession)) ?: hcSession
                    } else {
                        hcSession
                    }
                    repository.saveSession(toSave)
                    importedCount++
                }
            }.onFailure { errors.add("Sleep read failed: ${it.message}") }
        }

        // 2. Read Daily Vitals (HR, RHR, SpO2, Respiratory Rate, Steps, Exercise)
        runCatching {
            val todayIso = LocalDate.now(zone).toString()
            val dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant()
            val dayRange = TimeRangeFilter.between(dayStart, end)

            val avgHr = if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
                val hrs = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, dayRange)).records
                    .flatMap { it.samples }.map { it.beatsPerMinute.toDouble() }
                if (hrs.isNotEmpty()) hrs.average() else null
            } else null

            val rhr = if (HealthPermission.getReadPermission(RestingHeartRateRecord::class) in granted) {
                client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, dayRange)).records
                    .lastOrNull()?.beatsPerMinute?.toDouble()
            } else null

            val spo2 = if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
                val vals = client.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, dayRange)).records
                    .map { it.percentage.value }
                if (vals.isNotEmpty()) vals.average() else null
            } else null

            val resp = if (HealthPermission.getReadPermission(RespiratoryRateRecord::class) in granted) {
                val vals = client.readRecords(ReadRecordsRequest(RespiratoryRateRecord::class, dayRange)).records
                    .map { it.rate }
                if (vals.isNotEmpty()) vals.average() else null
            } else null

            val steps = if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
                client.readRecords(ReadRecordsRequest(StepsRecord::class, dayRange)).records
                    .sumOf { it.count }.takeIf { it > 0 }
            } else null

            val exerciseMin = if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
                client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, dayRange)).records
                    .sumOf { ((it.endTime.toEpochMilli() - it.startTime.toEpochMilli()) / 60_000L).toInt() }
                    .takeIf { it > 0 }
            } else null

            if (listOf(avgHr, rhr, spo2, resp, steps, exerciseMin).any { it != null }) {
                repository.saveHealthVitals(
                    HealthVitalsSnapshot(
                        dateIso = todayIso,
                        avgHeartRateBpm = avgHr,
                        restingHeartRateBpm = rhr,
                        avgSpo2Percent = spo2,
                        avgRespiratoryRateRpm = resp,
                        dailySteps = steps,
                        activeExerciseMinutes = exerciseMin,
                        sourceApp = "Health Connect",
                        syncedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        }.onFailure { errors.add("Vitals read failed: ${it.message}") }

        // 3. Write SleepMind-estimated sessions (deduplicated via clientRecordId, NEVER fabricating stages!)
        if (HealthPermission.getWritePermission(SleepSessionRecord::class) in granted) {
            runCatching {
                val localOnly = repository.getAllSessionsChronological()
                    .filter { it.source == SleepSource.SLEEPMIND_ESTIMATED || it.source == SleepSource.MANUAL_CORRECTION }
                    .takeLast(7)

                val recordsToInsert = localOnly.map { session ->
                    val startInstant = Instant.ofEpochMilli(session.bedtimeEpochMs)
                    val endInstant = Instant.ofEpochMilli(session.wakeUpEpochMs)
                    val z = runCatching { ZoneId.of(session.timezoneId) }.getOrDefault(zone)
                    SleepSessionRecord(
                        startTime = startInstant,
                        startZoneOffset = z.rules.getOffset(startInstant),
                        endTime = endInstant,
                        endZoneOffset = z.rules.getOffset(endInstant),
                        title = "SleepMind Estimate (${session.confidenceScore}% confidence)",
                        notes = "Estimated from passive smartphone activity. Sleep stages are not fabricated.",
                        stages = emptyList(), // NEVER fabricate stages
                        metadata = Metadata(
                            clientRecordId = "sleepmind_${session.dateIso}",
                            clientRecordVersion = session.wakeUpEpochMs
                        )
                    )
                }
                if (recordsToInsert.isNotEmpty()) {
                    client.insertRecords(recordsToInsert)
                    exportedCount = recordsToInsert.size
                }
            }.onFailure { errors.add("Sleep export failed: ${it.message}") }
        }

        val nowMs = System.currentTimeMillis()
        if (errors.isEmpty()) {
            prefs.recordHealthConnectSync(nowMs)
        }
        val finalState = HealthSyncState(
            status = when {
                errors.isEmpty() -> HealthSyncStatus.SUCCESS
                importedCount > 0 || exportedCount > 0 -> HealthSyncStatus.PARTIAL
                else -> HealthSyncStatus.ERROR
            },
            lastSyncEpochMs = nowMs,
            lastErrorMessage = errors.joinToString("; ").ifBlank { null },
            importedSessionsCount = importedCount,
            exportedSessionsCount = exportedCount,
            conflictsResolvedCount = conflictsCount,
            grantedPermissionsCount = granted.size,
            totalRequestedPermissionsCount = requiredPermissions.size
        )
        _syncState.value = finalState
        return finalState
    }

    private fun mapStageType(stage: Int): SleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_AWAKE -> SleepStageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStageType.SLEEPING
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.OUT_OF_BED
        else -> SleepStageType.UNKNOWN
    }
}
