package com.sleepmind.core.model

enum class SleepSource {
    SLEEPMIND_ESTIMATED,
    HEALTH_CONNECT_WEARABLE,
    HEALTH_CONNECT_APP,
    MANUAL_ENTRY,
    MANUAL_CORRECTION
}

enum class ConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW
}

enum class InterruptionClassification {
    UNCLASSIFIED,
    GENUINE_AWAKENING,
    ACCIDENTAL_UNLOCK,
    CHECKING_TIME,
    OTHER
}

enum class SleepStageType {
    AWAKE,
    LIGHT,
    DEEP,
    REM,
    SLEEPING,
    OUT_OF_BED,
    UNKNOWN
}

data class NighttimeInterruption(
    val id: Long = 0L,
    val sessionId: Long = 0L,
    val timestampEpochMs: Long,
    val durationMs: Long,
    val unlockCount: Int = 1,
    val classification: InterruptionClassification = InterruptionClassification.UNCLASSIFIED,
    val note: String = ""
)

data class SleepStageSegment(
    val id: Long = 0L,
    val sessionId: Long = 0L,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val stageType: SleepStageType
)

data class SleepSession(
    val id: Long = 0L,
    val dateIso: String,
    val bedtimeEpochMs: Long,
    val estimatedSleepOnsetEpochMs: Long,
    val wakeUpEpochMs: Long,
    val lastNightInteractionEpochMs: Long,
    val firstMorningInteractionEpochMs: Long,
    val timeInBedMinutes: Int,
    val estimatedSleepMinutes: Int,
    val confidenceScore: Int,
    val confidenceLevel: ConfidenceLevel,
    val uncertaintyMinutes: Int,
    val supportingEvidence: List<String> = emptyList(),
    val alternativeExplanations: List<String> = emptyList(),
    val source: SleepSource = SleepSource.SLEEPMIND_ESTIMATED,
    val sourceAppPackage: String? = null,
    val isUserCorrected: Boolean = false,
    val healthConnectRecordId: String? = null,
    val timezoneId: String = "UTC",
    val interruptions: List<NighttimeInterruption> = emptyList(),
    val stages: List<SleepStageSegment> = emptyList(),
    val conflictNote: String? = null,
    val note: String = ""
) {
    val sleepEfficiencyPercent: Float?
        get() = if (timeInBedMinutes > 0 && (source == SleepSource.HEALTH_CONNECT_WEARABLE || isUserCorrected || confidenceScore >= 70)) {
            ((estimatedSleepMinutes.toFloat() / timeInBedMinutes.toFloat()) * 100f).coerceIn(0f, 100f)
        } else {
            null
        }
}
