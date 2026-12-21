package com.sleepmind.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SleepMindDatabaseMigrationTest {
    @Test
    fun `migration 1 to 2 has valid version bounds`() {
        val migration = SleepMindDatabase.MIGRATION_1_2
        assertNotNull(migration)
        assertEquals(1, migration.startVersion)
        assertEquals(2, migration.endVersion)
    }
}
