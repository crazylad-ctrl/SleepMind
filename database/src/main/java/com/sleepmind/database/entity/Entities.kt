package com.sleepmind.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "phone_events",
    indices = [Index(value = ["timestampEpochMs", "eventType"], unique = true)]
)
data class PhoneEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMs: Long,
    val eventType: String,
    val appCategory: String? = null,
    val durationMs: Long = 0L,
    val source: String,
    val timezoneId: String
)

@Entity(
    tableName = "sleep_sessions",
    indices = [Index(value = ["dateIso"], unique = true), Index(value = ["healthConnectRecordId"])]
)
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val bedtimeEpochMs: Long,
    val estimatedSleepOnsetEpochMs: Long,
    val wakeUpEpochMs: Long,
    val lastNightInteractionEpochMs: Long,
    val firstMorningInteractionEpochMs: Long,
    val timeInBedMinutes: Int,
    val estimatedSleepMinutes: Int,
    val confidenceScore: Int,
    val confidenceLevel: String,
    val uncertaintyMinutes: Int,
    val supportingEvidenceJson: String,
    val alternativeExplanationsJson: String,
    val source: String,
    val sourceAppPackage: String?,
    val isUserCorrected: Boolean,
    val healthConnectRecordId: String?,
    val timezoneId: String,
    val conflictNote: String?,
    val note: String
)

@Entity(
    tableName = "nighttime_interruptions",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class InterruptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val timestampEpochMs: Long,
    val durationMs: Long,
    val unlockCount: Int,
    val classification: String,
    val note: String
)

@Entity(
    tableName = "sleep_stages",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class SleepStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val stageType: String
)

@Entity(
    tableName = "sleep_journals",
    indices = [Index(value = ["dateIso"], unique = true)]
)
data class SleepJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val createdAtEpochMs: Long,
    val restedRating: Int,
    val fallAsleepEaseRating: Int,
    val wokeUpDuringNight: Boolean,
    val rememberedDreams: Boolean,
    val overallQualityRating: Int,
    val notes: String,
    val skipped: Boolean
)

@Entity(
    tableName = "sleep_environments",
    indices = [Index(value = ["dateIso"], unique = true)]
)
data class EnvironmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val roomTempCelsius: Float?,
    val noiseLevelDb: Float?,
    val lightLux: Float?,
    val notes: String
)

@Entity(
    tableName = "naps",
    indices = [Index(value = ["dateIso"])]
)
data class NapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateIso: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val durationMinutes: Int,
    val source: String,
    val confidenceScore: Int,
    val confirmed: Boolean,
    val note: String
)

@Entity(tableName = "health_vitals")
data class HealthVitalsEntity(
    @PrimaryKey val dateIso: String,
    val avgHeartRateBpm: Double?,
    val restingHeartRateBpm: Double?,
    val avgSpo2Percent: Double?,
    val avgRespiratoryRateRpm: Double?,
    val dailySteps: Long?,
    val activeExerciseMinutes: Int?,
    val sourceApp: String?,
    val syncedAtEpochMs: Long
)

@Entity(tableName = "smart_alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
    val daysOfWeekMask: Int,
    val gradualVolumeSeconds: Int,
    val snoozeMinutes: Int,
    val vibrate: Boolean,
    val ringtoneUri: String?
)

@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val alarmId: Long,
    val label: String,
    val scheduledEpochMs: Long,
    val triggeredEpochMs: Long,
    val dismissedEpochMs: Long?,
    val snoozeCount: Int,
    val usedExactAlarm: Boolean
)

@Entity(tableName = "coach_recommendations_log")
data class CoachRecommendationLogEntity(
    @PrimaryKey val recommendationId: String,
    val createdDateIso: String,
    val title: String,
    val baselineSleepMinutes: Int,
    val lastEvaluatedOutcome: String?
)
