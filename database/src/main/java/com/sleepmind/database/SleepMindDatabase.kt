package com.sleepmind.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sleepmind.database.dao.JournalAndExtrasDao
import com.sleepmind.database.dao.PhoneEventDao
import com.sleepmind.database.dao.SleepSessionDao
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

@Database(
    entities = [
        PhoneEventEntity::class,
        SleepSessionEntity::class,
        InterruptionEntity::class,
        SleepStageEntity::class,
        SleepJournalEntity::class,
        EnvironmentEntity::class,
        NapEntity::class,
        HealthVitalsEntity::class,
        AlarmEntity::class,
        AlarmHistoryEntity::class,
        CoachRecommendationLogEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class SleepMindDatabase : RoomDatabase() {
    abstract fun phoneEventDao(): PhoneEventDao
    abstract fun sleepSessionDao(): SleepSessionDao
    abstract fun journalAndExtrasDao(): JournalAndExtrasDao

    companion object {
        const val DB_NAME = "sleepmind_encrypted.db"

        /**
         * Explicit migration from schema v1 to v2 (adds coach_recommendations_log & conflictNote column).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coach_recommendations_log` (
                        `recommendationId` TEXT NOT NULL,
                        `createdDateIso` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `baselineSleepMinutes` INTEGER NOT NULL,
                        `lastEvaluatedOutcome` TEXT,
                        PRIMARY KEY(`recommendationId`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
