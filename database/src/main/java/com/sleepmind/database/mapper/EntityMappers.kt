package com.sleepmind.database.mapper

import com.sleepmind.core.model.AlarmHistoryEntry
import com.sleepmind.core.model.ConfidenceLevel
import com.sleepmind.core.model.EventSource
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.HealthVitalsSnapshot
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.NapRecord
import com.sleepmind.core.model.NapSource
import com.sleepmind.core.model.NighttimeInterruption
import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.core.model.SleepEnvironmentEntry
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepSource
import com.sleepmind.core.model.SleepStageSegment
import com.sleepmind.core.model.SleepStageType
import com.sleepmind.core.model.SmartAlarmConfig
import com.sleepmind.database.entity.AlarmEntity
import com.sleepmind.database.entity.AlarmHistoryEntity
import com.sleepmind.database.entity.EnvironmentEntity
import com.sleepmind.database.entity.HealthVitalsEntity
import com.sleepmind.database.entity.InterruptionEntity
import com.sleepmind.database.entity.NapEntity
import com.sleepmind.database.entity.PhoneEventEntity
import com.sleepmind.database.entity.SleepJournalEntity
import com.sleepmind.database.entity.SleepSessionEntity
import com.sleepmind.database.entity.SleepStageEntity

private const val DELIM = "\u001F"

fun PhoneEventEntity.toDomain() = PhoneActivityEvent(
    id = id,
    timestampEpochMs = timestampEpochMs,
    eventType = runCatching { EventType.valueOf(eventType) }.getOrDefault(EventType.SCREEN_OFF),
    appCategory = appCategory,
    durationMs = durationMs,
    source = runCatching { EventSource.valueOf(source) }.getOrDefault(EventSource.USAGE_EVENTS),
    timezoneId = timezoneId
)

fun PhoneActivityEvent.toEntity() = PhoneEventEntity(
    id = id,
    timestampEpochMs = timestampEpochMs,
    eventType = eventType.name,
    appCategory = appCategory,
    durationMs = durationMs,
    source = source.name,
    timezoneId = timezoneId
)

fun InterruptionEntity.toDomain() = NighttimeInterruption(
    id = id,
    sessionId = sessionId,
    timestampEpochMs = timestampEpochMs,
    durationMs = durationMs,
    unlockCount = unlockCount,
    classification = runCatching { InterruptionClassification.valueOf(classification) }
        .getOrDefault(InterruptionClassification.UNCLASSIFIED),
    note = note
)

fun NighttimeInterruption.toEntity(sessionId: Long) = InterruptionEntity(
    id = id,
    sessionId = sessionId,
    timestampEpochMs = timestampEpochMs,
    durationMs = durationMs,
    unlockCount = unlockCount,
    classification = classification.name,
    note = note
)

fun SleepStageEntity.toDomain() = SleepStageSegment(
    id = id,
    sessionId = sessionId,
    startEpochMs = startEpochMs,
    endEpochMs = endEpochMs,
    stageType = runCatching { SleepStageType.valueOf(stageType) }.getOrDefault(SleepStageType.UNKNOWN)
)

fun SleepStageSegment.toEntity(sessionId: Long) = SleepStageEntity(
    id = id,
    sessionId = sessionId,
    startEpochMs = startEpochMs,
    endEpochMs = endEpochMs,
    stageType = stageType.name
)

fun SleepSessionEntity.toDomain(
    interruptions: List<NighttimeInterruption> = emptyList(),
    stages: List<SleepStageSegment> = emptyList()
) = SleepSession(
    id = id,
    dateIso = dateIso,
    bedtimeEpochMs = bedtimeEpochMs,
    estimatedSleepOnsetEpochMs = estimatedSleepOnsetEpochMs,
    wakeUpEpochMs = wakeUpEpochMs,
    lastNightInteractionEpochMs = lastNightInteractionEpochMs,
    firstMorningInteractionEpochMs = firstMorningInteractionEpochMs,
    timeInBedMinutes = timeInBedMinutes,
    estimatedSleepMinutes = estimatedSleepMinutes,
    confidenceScore = confidenceScore,
    confidenceLevel = runCatching { ConfidenceLevel.valueOf(confidenceLevel) }.getOrDefault(ConfidenceLevel.MEDIUM),
    uncertaintyMinutes = uncertaintyMinutes,
    supportingEvidence = supportingEvidenceJson.split(DELIM).filter { it.isNotBlank() },
    alternativeExplanations = alternativeExplanationsJson.split(DELIM).filter { it.isNotBlank() },
    source = runCatching { SleepSource.valueOf(source) }.getOrDefault(SleepSource.SLEEPMIND_ESTIMATED),
    sourceAppPackage = sourceAppPackage,
    isUserCorrected = isUserCorrected,
    healthConnectRecordId = healthConnectRecordId,
    timezoneId = timezoneId,
    interruptions = interruptions,
    stages = stages,
    conflictNote = conflictNote,
    note = note
)

fun SleepSession.toEntity() = SleepSessionEntity(
    id = id,
    dateIso = dateIso,
    bedtimeEpochMs = bedtimeEpochMs,
    estimatedSleepOnsetEpochMs = estimatedSleepOnsetEpochMs,
    wakeUpEpochMs = wakeUpEpochMs,
    lastNightInteractionEpochMs = lastNightInteractionEpochMs,
    firstMorningInteractionEpochMs = firstMorningInteractionEpochMs,
    timeInBedMinutes = timeInBedMinutes,
    estimatedSleepMinutes = estimatedSleepMinutes,
    confidenceScore = confidenceScore,
    confidenceLevel = confidenceLevel.name,
    uncertaintyMinutes = uncertaintyMinutes,
    supportingEvidenceJson = supportingEvidence.joinToString(DELIM),
    alternativeExplanationsJson = alternativeExplanations.joinToString(DELIM),
    source = source.name,
    sourceAppPackage = sourceAppPackage,
    isUserCorrected = isUserCorrected,
    healthConnectRecordId = healthConnectRecordId,
    timezoneId = timezoneId,
    conflictNote = conflictNote,
    note = note
)

fun SleepJournalEntity.toDomain() = SleepJournalEntry(
    id, dateIso, createdAtEpochMs, restedRating, fallAsleepEaseRating,
    wokeUpDuringNight, rememberedDreams, overallQualityRating, notes, skipped
)

fun SleepJournalEntry.toEntity() = SleepJournalEntity(
    id, dateIso, createdAtEpochMs, restedRating, fallAsleepEaseRating,
    wokeUpDuringNight, rememberedDreams, overallQualityRating, notes, skipped
)

fun EnvironmentEntity.toDomain() = SleepEnvironmentEntry(id, dateIso, roomTempCelsius, noiseLevelDb, lightLux, notes)
fun SleepEnvironmentEntry.toEntity() = EnvironmentEntity(id, dateIso, roomTempCelsius, noiseLevelDb, lightLux, notes)

fun NapEntity.toDomain() = NapRecord(
    id, dateIso, startEpochMs, endEpochMs, durationMinutes,
    runCatching { NapSource.valueOf(source) }.getOrDefault(NapSource.MANUAL),
    confidenceScore, confirmed, note
)

fun NapRecord.toEntity() = NapEntity(
    id, dateIso, startEpochMs, endEpochMs, durationMinutes,
    source.name, confidenceScore, confirmed, note
)

fun HealthVitalsEntity.toDomain() = HealthVitalsSnapshot(
    dateIso, avgHeartRateBpm, restingHeartRateBpm, avgSpo2Percent,
    avgRespiratoryRateRpm, dailySteps, activeExerciseMinutes, sourceApp, syncedAtEpochMs
)

fun HealthVitalsSnapshot.toEntity() = HealthVitalsEntity(
    dateIso, avgHeartRateBpm, restingHeartRateBpm, avgSpo2Percent,
    avgRespiratoryRateRpm, dailySteps, activeExerciseMinutes, sourceApp, syncedAtEpochMs
)

fun AlarmEntity.toDomain() = SmartAlarmConfig(
    id, label, hour, minute, enabled, daysOfWeekMask, gradualVolumeSeconds, snoozeMinutes, vibrate, ringtoneUri
)

fun SmartAlarmConfig.toEntity() = AlarmEntity(
    id, label, hour, minute, enabled, daysOfWeekMask, gradualVolumeSeconds, snoozeMinutes, vibrate, ringtoneUri
)

fun AlarmHistoryEntity.toDomain() = AlarmHistoryEntry(
    id, alarmId, label, scheduledEpochMs, triggeredEpochMs, dismissedEpochMs, snoozeCount, usedExactAlarm
)

fun AlarmHistoryEntry.toEntity() = AlarmHistoryEntity(
    id, alarmId, label, scheduledEpochMs, triggeredEpochMs, dismissedEpochMs, snoozeCount, usedExactAlarm
)
