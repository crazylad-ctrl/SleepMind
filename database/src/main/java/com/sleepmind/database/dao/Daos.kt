package com.sleepmind.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.sleepmind.database.entity.AlarmEntity
import com.sleepmind.database.entity.AlarmHistoryEntity
import com.sleepmind.database.entity.CoachRecommendationLogEntity
import com.sleepmind.database.entity.EnvironmentEntity
import com.sleepmind.database.entity.HealthVitalsEntity
import com.sleepmind.database.entity.InterruptionEntity
import com.sleepmind.database.entity.NapEntity
import com.sleepmind.database.entity.PhoneEventEntity
import com.sleepmind.database.entity.SleepJournalEntity
import com.sleepmind.database.entity.SleepSessionEntity
import com.sleepmind.database.entity.SleepStageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PhoneEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(events: List<PhoneEventEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: PhoneEventEntity)

    @Query("SELECT * FROM phone_events WHERE timestampEpochMs BETWEEN :startMs AND :endMs ORDER BY timestampEpochMs ASC")
    suspend fun getEventsBetween(startMs: Long, endMs: Long): List<PhoneEventEntity>

    @Query("SELECT * FROM phone_events ORDER BY timestampEpochMs DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 200): Flow<List<PhoneEventEntity>>

    @Query("SELECT COUNT(*) FROM phone_events")
    fun observeEventCount(): Flow<Int>

    @Query("DELETE FROM phone_events WHERE timestampEpochMs < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)

    @Query("DELETE FROM phone_events")
    suspend fun deleteAll()
}

@Dao
interface SleepSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SleepSessionEntity): Long

    @Query("SELECT * FROM sleep_sessions WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getByDate(dateIso: String): SleepSessionEntity?

    @Query("SELECT * FROM sleep_sessions ORDER BY dateIso DESC")
    fun observeAllSessions(): Flow<List<SleepSessionEntity>>

    @Query("SELECT * FROM sleep_sessions ORDER BY dateIso ASC")
    suspend fun getAllChronological(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_sessions WHERE healthConnectRecordId = :hcId LIMIT 1")
    suspend fun getByHealthConnectId(hcId: String): SleepSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterruptions(items: List<InterruptionEntity>)

    @Query("DELETE FROM nighttime_interruptions WHERE sessionId = :sessionId")
    suspend fun deleteInterruptionsForSession(sessionId: Long)

    @Query("SELECT * FROM nighttime_interruptions WHERE sessionId = :sessionId ORDER BY timestampEpochMs ASC")
    suspend fun getInterruptionsForSession(sessionId: Long): List<InterruptionEntity>

    @Query("SELECT * FROM nighttime_interruptions ORDER BY timestampEpochMs ASC")
    fun observeAllInterruptions(): Flow<List<InterruptionEntity>>

    @Query("UPDATE nighttime_interruptions SET classification = :classification, note = :note WHERE id = :id")
    suspend fun updateInterruptionClassification(id: Long, classification: String, note: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStages(stages: List<SleepStageEntity>)

    @Query("DELETE FROM sleep_stages WHERE sessionId = :sessionId")
    suspend fun deleteStagesForSession(sessionId: Long)

    @Query("SELECT * FROM sleep_stages WHERE sessionId = :sessionId ORDER BY startEpochMs ASC")
    suspend fun getStagesForSession(sessionId: Long): List<SleepStageEntity>

    @Query("SELECT * FROM sleep_stages ORDER BY startEpochMs ASC")
    fun observeAllStages(): Flow<List<SleepStageEntity>>

    @Transaction
    suspend fun saveFullSession(
        session: SleepSessionEntity,
        interruptions: List<InterruptionEntity>,
        stages: List<SleepStageEntity>
    ): Long {
        val existing = getByDate(session.dateIso)
        val entityToSave = if (existing != null) session.copy(id = existing.id) else session
        val sessionId = upsertSession(entityToSave)
        deleteInterruptionsForSession(sessionId)
        deleteStagesForSession(sessionId)
        if (interruptions.isNotEmpty()) {
            insertInterruptions(interruptions.map { it.copy(id = 0L, sessionId = sessionId) })
        }
        if (stages.isNotEmpty()) {
            insertStages(stages.map { it.copy(id = 0L, sessionId = sessionId) })
        }
        return sessionId
    }

    @Query("DELETE FROM sleep_sessions")
    suspend fun deleteAll()
}

@Dao
interface JournalAndExtrasDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJournal(entry: SleepJournalEntity)

    @Query("SELECT * FROM sleep_journals ORDER BY dateIso DESC")
    fun observeJournals(): Flow<List<SleepJournalEntity>>

    @Query("SELECT * FROM sleep_journals ORDER BY dateIso ASC")
    suspend fun getAllJournals(): List<SleepJournalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnvironment(entry: EnvironmentEntity)

    @Query("SELECT * FROM sleep_environments ORDER BY dateIso DESC")
    fun observeEnvironments(): Flow<List<EnvironmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNap(nap: NapEntity): Long

    @Query("SELECT * FROM naps ORDER BY startEpochMs DESC")
    fun observeNaps(): Flow<List<NapEntity>>

    @Query("DELETE FROM naps WHERE id = :id")
    suspend fun deleteNap(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthVitals(vitals: HealthVitalsEntity)

    @Query("SELECT * FROM health_vitals ORDER BY dateIso DESC")
    fun observeHealthVitals(): Flow<List<HealthVitalsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: AlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Query("DELETE FROM smart_alarms WHERE id = :id")
    suspend fun deleteAlarm(id: Long)

    @Query("SELECT * FROM smart_alarms ORDER BY hour ASC, minute ASC")
    fun observeAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM smart_alarms WHERE enabled = 1")
    suspend fun getEnabledAlarms(): List<AlarmEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarmHistory(entry: AlarmHistoryEntity)

    @Query("SELECT * FROM alarm_history ORDER BY triggeredEpochMs DESC LIMIT 50")
    fun observeAlarmHistory(): Flow<List<AlarmHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoachLog(log: CoachRecommendationLogEntity)

    @Query("SELECT * FROM coach_recommendations_log")
    suspend fun getAllCoachLogs(): List<CoachRecommendationLogEntity>

    @Query("DELETE FROM sleep_journals")
    suspend fun deleteAllJournals()

    @Query("DELETE FROM sleep_environments")
    suspend fun deleteAllEnvironments()

    @Query("DELETE FROM naps")
    suspend fun deleteAllNaps()

    @Query("DELETE FROM health_vitals")
    suspend fun deleteAllVitals()

    @Query("DELETE FROM smart_alarms")
    suspend fun deleteAllAlarms()

    @Query("DELETE FROM alarm_history")
    suspend fun deleteAllAlarmHistory()

    @Query("DELETE FROM coach_recommendations_log")
    suspend fun deleteAllCoachLogs()
}
