package com.sleepmind.database.di

import android.content.Context
import androidx.room.Room
import com.sleepmind.database.SleepMindDatabase
import com.sleepmind.database.backup.DatabaseBackupManager
import com.sleepmind.database.prefs.SleepPreferencesRepository
import com.sleepmind.database.security.DatabaseKeyManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SleepMindDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = DatabaseKeyManager(context).getOrCreateDatabasePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(
            context,
            SleepMindDatabase::class.java,
            SleepMindDatabase.DB_NAME
        )
            .openHelperFactory(factory)
            .addMigrations(SleepMindDatabase.MIGRATION_1_2)
            .build()
    }

    @Provides
    @Singleton
    fun providePreferencesRepository(@ApplicationContext context: Context): SleepPreferencesRepository {
        return SleepPreferencesRepository(context)
    }

    @Provides
    @Singleton
    fun provideBackupManager(@ApplicationContext context: Context): DatabaseBackupManager {
        return DatabaseBackupManager(context)
    }
}
