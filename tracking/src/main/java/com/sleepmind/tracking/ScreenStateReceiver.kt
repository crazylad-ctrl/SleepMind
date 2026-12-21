package com.sleepmind.tracking

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.sleepmind.core.model.EventSource
import com.sleepmind.core.model.EventType
import com.sleepmind.core.model.PhoneActivityEvent
import com.sleepmind.database.repository.SleepRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Runtime-registered receiver capturing live screen-on, screen-off, unlock, and charger events
 * while the app process is active (complementing UsageEvents historical backfill).
 */
class ScreenStateReceiver(
    private val repository: SleepRepository
) : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val type = when (intent.action) {
            Intent.ACTION_SCREEN_OFF -> EventType.SCREEN_OFF
            Intent.ACTION_SCREEN_ON -> EventType.SCREEN_ON
            Intent.ACTION_USER_PRESENT -> EventType.DEVICE_UNLOCKED
            Intent.ACTION_POWER_CONNECTED -> EventType.POWER_CONNECTED
            Intent.ACTION_POWER_DISCONNECTED -> EventType.POWER_DISCONNECTED
            else -> return
        }
        val pending = goAsync()
        val now = System.currentTimeMillis()
        val tz = ZoneId.systemDefault().id
        scope.launch {
            try {
                repository.insertPhoneEvent(
                    PhoneActivityEvent(
                        timestampEpochMs = now,
                        eventType = type,
                        source = EventSource.BROADCAST_RECEIVER,
                        timezoneId = tz
                    )
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun buildIntentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
    }
}
