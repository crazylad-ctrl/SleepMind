package com.sleepmind.core.model

enum class HealthSyncStatus {
    IDLE,
    SYNCING,
    SUCCESS,
    PARTIAL,
    ERROR,
    PERMISSION_REQUIRED,
    UNAVAILABLE
}

data class HealthVitalsSnapshot(
    val dateIso: String,
    val avgHeartRateBpm: Double? = null,
    val restingHeartRateBpm: Double? = null,
    val avgSpo2Percent: Double? = null,
    val avgRespiratoryRateRpm: Double? = null,
    val dailySteps: Long? = null,
    val activeExerciseMinutes: Int? = null,
    val sourceApp: String? = null,
    val syncedAtEpochMs: Long = 0L
)

data class HealthSyncState(
    val status: HealthSyncStatus = HealthSyncStatus.IDLE,
    val lastSyncEpochMs: Long? = null,
    val lastErrorMessage: String? = null,
    val importedSessionsCount: Int = 0,
    val exportedSessionsCount: Int = 0,
    val conflictsResolvedCount: Int = 0,
    val grantedPermissionsCount: Int = 0,
    val totalRequestedPermissionsCount: Int = 0
)
