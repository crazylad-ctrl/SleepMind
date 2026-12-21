package com.sleepmind.core.model

data class SleepJournalEntry(
    val id: Long = 0L,
    val dateIso: String,
    val createdAtEpochMs: Long,
    val restedRating: Int = 3,
    val fallAsleepEaseRating: Int = 3,
    val wokeUpDuringNight: Boolean = false,
    val rememberedDreams: Boolean = false,
    val overallQualityRating: Int = 3,
    val notes: String = "",
    val skipped: Boolean = false
)

data class SleepEnvironmentEntry(
    val id: Long = 0L,
    val dateIso: String,
    val roomTempCelsius: Float? = null,
    val noiseLevelDb: Float? = null,
    val lightLux: Float? = null,
    val notes: String = ""
)

enum class NapSource {
    AUTO_DETECTED,
    MANUAL
}

data class NapRecord(
    val id: Long = 0L,
    val dateIso: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val durationMinutes: Int,
    val source: NapSource = NapSource.MANUAL,
    val confidenceScore: Int = 50,
    val confirmed: Boolean = false,
    val note: String = ""
)
