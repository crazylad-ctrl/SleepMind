package com.sleepmind.tracking

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.sleepmind.core.model.EventSource
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.PhoneActivityEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class CollectionOutcome(
    val events: List<PhoneActivityEvent>,
    val permissionGranted: Boolean,
    val note: String
)

@Singleton
class UsageStatsCollector @Inject constructor(
    @ApplicationContext private val context: Context,
    private val compat: DeviceCompatibilityHelper
) {
    fun collectEvents(
        startEpochMs: Long,
        endEpochMs: Long,
        includeAppCategorySignals: Boolean = false
    ): CollectionOutcome {
        if (!compat.hasUsageStatsPermission()) {
            return CollectionOutcome(
                events = emptyList(),
                permissionGranted = false,
                note = "Usage Access permission not granted; passive phone event collection paused."
            )
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return CollectionOutcome(emptyList(), true, "UsageStatsManager unavailable on this device.")

        val usageEvents = runCatching { usm.queryEvents(startEpochMs, endEpochMs) }.getOrNull()
            ?: return CollectionOutcome(emptyList(), true, "UsageEvents query returned null.")

        val tz = ZoneId.systemDefault().id
        val collected = mutableListOf<PhoneActivityEvent>()
        val event = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val mappedType = when (event.eventType) {
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EventType.SCREEN_OFF
                UsageEvents.Event.SCREEN_INTERACTIVE -> EventType.SCREEN_INTERACTIVE
                UsageEvents.Event.KEYGUARD_HIDDEN -> EventType.DEVICE_UNLOCKED
                UsageEvents.Event.KEYGUARD_SHOWN -> EventType.DEVICE_LOCKED
                UsageEvents.Event.ACTIVITY_RESUMED -> if (includeAppCategorySignals) EventType.APP_FOREGROUND else null
                else -> null
            } ?: continue

            val category = if (mappedType == EventType.APP_FOREGROUND) {
                classifyPackageMinimal(event.packageName)
            } else null

            collected.add(
                PhoneActivityEvent(
                    timestampEpochMs = event.timeStamp,
                    eventType = mappedType,
                    appCategory = category,
                    source = EventSource.USAGE_EVENTS,
                    timezoneId = tz
                )
            )
        }

        return CollectionOutcome(
            events = collected,
            permissionGranted = true,
            note = "Collected ${collected.size} system events."
        )
    }

    /**
     * Privacy-minimal categorization: avoids storing raw sensitive app names when only behavioral context is needed.
     */
    private fun classifyPackageMinimal(pkg: String?): String {
        val p = pkg?.lowercase().orEmpty()
        return when {
            p.contains("youtube") || p.contains("netflix") || p.contains("video") -> "video"
            p.contains("instagram") || p.contains("tiktok") || p.contains("twitter") || p.contains("reddit") || p.contains("facebook") -> "social"
            p.contains("whatsapp") || p.contains("telegram") || p.contains("messaging") -> "messaging"
            p.contains("kindle") || p.contains("books") || p.contains("reader") -> "reading"
            p.contains("clock") || p.contains("alarm") -> "clock"
            else -> "general"
        }
    }
}
