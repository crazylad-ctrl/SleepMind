package com.sleepmind.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class SmartAlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_TRIGGER = "com.sleepmind.alarm.TRIGGER"
        const val ACTION_DISMISS = "com.sleepmind.alarm.DISMISS"
        const val ACTION_SNOOZE = "com.sleepmind.alarm.SNOOZE"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_LABEL = "alarm_label"
        const val EXTRA_GRADUAL_SEC = "gradual_sec"
        const val EXTRA_SNOOZE_MIN = "snooze_min"
        const val EXTRA_VIBRATE = "vibrate"
        const val EXTRA_SCHEDULED_MS = "scheduled_ms"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TRIGGER -> {
                val svc = Intent(context, SmartAlarmService::class.java).apply {
                    putExtras(intent)
                }
                ContextCompat.startForegroundService(context, svc)
            }
            ACTION_DISMISS, ACTION_SNOOZE -> {
                val svc = Intent(context, SmartAlarmService::class.java).apply {
                    action = intent.action
                    putExtras(intent)
                }
                context.startService(svc)
            }
        }
    }
}
