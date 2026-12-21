package com.sleepmind.database.repository

import com.sleepmind.core.model.AlarmHistoryEntry
import com.sleepmind.core.model.HealthVitalsSnapshot
import com.sleepmind.core.model.InterruptionClassification
import com.sleepmind.core.model.NapRecord
import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.core.model.SleepEnvironmentEntry
import com.sleepmind.core.model.SleepJournalEntry
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SmartAlarmConfig
import com.sleepmind.database.SleepMindDatabase
import com.sleepmind.database.mapper.toDomain
import com.sleepmind.database.mapper.toEntity
import com.sleepmind.database.prefs.SleepPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SleepRepository @Inject constructor(
    private val db: SleepMindDatabase,
    private val prefs: SleepPreferencesRepository
) {
    private val eventDao = db.phoneEventDao()
    private val sessionDao = db.sleepSessionDao()
    private val extrasDao = db.journalAndExtrasDao()

    fun observeAllSessions(): Flow<List<SleepSession>> = combine(
        sessionDao.observeAllSessions(),
        sessionDao.observeAllInterruptions(),
        sessionDao.observeAllStages()
    ) { sessions, interruptions, stages ->
        val intrBySession = interruptions.groupBy { it.sessionId }
        val stagesBySession = stages.groupBy { it.sessionId }
        sessions.map { entity ->
            entity.toDomain(
                interruptions = intrBySession[entity.id].orEmpty().map { it.toDomain() },
                stages = stagesBySession[entity.id].orEmpty().map { it.toDomain() }
            )
        }
    }

    suspend fun getAllSessionsChronological(): List<SleepSession> {
        return sessionDao.getAllChronological().map { entity ->
            val intr = sessionDao.getInterruptionsForSession(entity.id).map { it.toDomain() }
            val stages = sessionDao.getStagesForSession(entity.id).map { it.toDomain() }
            entity.toDomain(intr, stages)
        }
    }

    suspend fun saveSession(session: SleepSession): Long {
        return sessionDao.saveFullSession(
            session = session.toEntity(),
            interruptions = session.interruptions.map { it.toEntity(session.id) },
            stages = session.stages.map { it.toEntity(session.id) }
        )
    }

    suspend fun updateInterruptionClassification(
        interruptionId: Long,
        classification: InterruptionClassification,
        note: String = ""
    ) {
        sessionDao.updateInterruptionClassification(interruptionId, classification.name, note)
    }

    suspend fun insertPhoneEvents(events: List<PhoneActivityEvent>) {
        if (events.isEmpty()) return
        eventDao.insertAll(events.map { it.toEntity() })
    }

    suspend fun insertPhoneEvent(event: PhoneActivityEvent) {
        eventDao.insert(event.toEntity())
    }

    suspend fun getPhoneEventsBetween(startMs: Long, endMs: Long): List<PhoneActivityEvent> {
        return eventDao.getEventsBetween(startMs, endMs).map { it.toDomain() }
    }

    fun observeEventCount(): Flow<Int> = eventDao.observeEventCount()
    fun observeRecentEvents(limit: Int = 100): Flow<List<PhoneActivityEvent>> =
        eventDao.observeRecentEvents(limit).map { list -> list.map { it.toDomain() } }

    fun observeJournals(): Flow<List<SleepJournalEntry>> =
        extrasDao.observeJournals().map { list -> list.map { it.toDomain() } }

    suspend fun saveJournal(entry: SleepJournalEntry) = extrasDao.upsertJournal(entry.toEntity())

    fun observeEnvironments(): Flow<List<SleepEnvironmentEntry>> =
        extrasDao.observeEnvironments().map { list -> list.map { it.toDomain() } }

    suspend fun saveEnvironment(entry: SleepEnvironmentEntry) = extrasDao.upsertEnvironment(entry.toEntity())

    fun observeNaps(): Flow<List<NapRecord>> =
        extrasDao.observeNaps().map { list -> list.map { it.toDomain() } }

    suspend fun saveNap(nap: NapRecord): Long = extrasDao.upsertNap(nap.toEntity())
    suspend fun deleteNap(id: Long) = extrasDao.deleteNap(id)

    fun observeHealthVitals(): Flow<List<HealthVitalsSnapshot>> =
        extrasDao.observeHealthVitals().map { list -> list.map { it.toDomain() } }

    suspend fun saveHealthVitals(vitals: HealthVitalsSnapshot) = extrasDao.upsertHealthVitals(vitals.toEntity())

    fun observeAlarms(): Flow<List<SmartAlarmConfig>> =
        extrasDao.observeAlarms().map { list -> list.map { it.toDomain() } }

    suspend fun saveAlarm(alarm: SmartAlarmConfig): Long = extrasDao.upsertAlarm(alarm.toEntity())
    suspend fun deleteAlarm(id: Long) = extrasDao.deleteAlarm(id)
    suspend fun getEnabledAlarms(): List<SmartAlarmConfig> = extrasDao.getEnabledAlarms().map { it.toDomain() }

    fun observeAlarmHistory(): Flow<List<AlarmHistoryEntry>> =
        extrasDao.observeAlarmHistory().map { list -> list.map { it.toDomain() } }

    suspend fun recordAlarmHistory(entry: AlarmHistoryEntry) = extrasDao.insertAlarmHistory(entry.toEntity())

    suspend fun deleteAllUserData() {
        eventDao.deleteAll()
        sessionDao.deleteAll()
        extrasDao.deleteAllJournals()
        extrasDao.deleteAllEnvironments()
        extrasDao.deleteAllNaps()
        extrasDao.deleteAllVitals()
        extrasDao.deleteAllAlarms()
        extrasDao.deleteAllAlarmHistory()
        extrasDao.deleteAllCoachLogs()
        prefs.clearAllPreferences()
    }
}
