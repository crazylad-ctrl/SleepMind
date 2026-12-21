package com.sleepmind.core.model

enum class EventType {
    SCREEN_OFF,
    SCREEN_ON,
    DEVICE_UNLOCKED,
    DEVICE_LOCKED,
    SCREEN_INTERACTIVE,
    APP_FOREGROUND,
    APP_BACKGROUND,
    POWER_CONNECTED,
    POWER_DISCONNECTED,
    DEVICE_BOOT
}

enum class EventSource {
    USAGE_EVENTS,
    BROADCAST_RECEIVER,
    BOOT_RECOVERY
}

data class PhoneActivityEvent(
    val id: Long = 0L,
    val timestampEpochMs: Long,
    val eventType: EventType,
    val appCategory: String? = null,
    val durationMs: Long = 0L,
    val source: EventSource = EventSource.USAGE_EVENTS,
    val timezoneId: String = "UTC"
)
