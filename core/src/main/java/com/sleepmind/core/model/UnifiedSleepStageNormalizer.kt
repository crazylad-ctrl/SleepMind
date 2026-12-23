package com.sleepmind.core.model

/**
 * Unified cross platform sleep stage taxonomy adapted from vitoksmile/HealthKMP (Apache-2.0),
 * closing Apple HealthKit gaps (InBed -> AWAKE_IN_BED, AsleepUnspecified -> SLEEPING)
 * and clamping overlapping third party wearable intervals safely without throwing.
 */
enum class UnifiedSleepStage {
    UNKNOWN,
    AWAKE,
    AWAKE_IN_BED,
    SLEEPING,
    OUT_OF_BED,
    LIGHT,
    DEEP,
    REM
}

data class NormalizedSleepStageInterval(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val stage: UnifiedSleepStage
)

object UnifiedSleepStageNormalizer {

    /**
     * Sorts intervals chronologically, bounds them inside [sessionStartMs, sessionEndMs],
     * and clamps overlapping wearable stages so downstream charts and Health Connect writes stay valid.
     */
    fun normalizeAndClamp(
        sessionStartMs: Long,
        sessionEndMs: Long,
        rawStages: List<NormalizedSleepStageInterval>
    ): List<NormalizedSleepStageInterval> {
        if (sessionEndMs <= sessionStartMs || rawStages.isEmpty()) return emptyList()
        val sorted = rawStages
            .mapNotNull { st ->
                val s = st.startEpochMs.coerceIn(sessionStartMs, sessionEndMs)
                val e = st.endEpochMs.coerceIn(sessionStartMs, sessionEndMs)
                if (e > s) st.copy(startEpochMs = s, endEpochMs = e) else null
            }
            .sortedBy { it.startEpochMs }

        val result = mutableListOf<NormalizedSleepStageInterval>()
        var cursor = sessionStartMs
        for (st in sorted) {
            val clampedStart = maxOf(st.startEpochMs, cursor)
            if (st.endEpochMs > clampedStart) {
                result.add(st.copy(startEpochMs = clampedStart))
                cursor = st.endEpochMs
            }
        }
        return result
    }
}
