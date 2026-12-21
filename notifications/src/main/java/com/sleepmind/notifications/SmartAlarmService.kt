package com.sleepmind.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.sleepmind.core.model.AlarmHistoryEntry
import com.sleepmind.database.repository.SleepRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Gentle wake-up alarm foreground service (ONLY runs while an alarm is actively ringing).
 * Ramps alarm volume gradually from low to target over gradualVolumeSeconds.
 */
@AndroidEntryPoint
class SmartAlarmService : Service() {

    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var repository: SleepRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var rampJob: Job? = null
    private var ringtone: Ringtone? = null
    private var originalAlarmVolume: Int = -1
    private var activeAlarmId: Long = 0L
    private var activeLabel: String = "Gentle Wake"
    private var activeScheduledMs: Long = 0L
    private var triggeredMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SmartAlarmReceiver.ACTION_DISMISS -> {
                stopAlarmAndLog(snoozed = false)
                return START_NOT_STICKY
            }
            SmartAlarmReceiver.ACTION_SNOOZE -> {
                stopAlarmAndLog(snoozed = true)
                return START_NOT_STICKY
            }
        }

        activeAlarmId = intent?.getLongExtra(SmartAlarmReceiver.EXTRA_ALARM_ID, 0L) ?: 0L
        activeLabel = intent?.getStringExtra(SmartAlarmReceiver.EXTRA_LABEL) ?: "Gentle Wake"
        val gradualSec = intent?.getIntExtra(SmartAlarmReceiver.EXTRA_GRADUAL_SEC, 45) ?: 45
        activeScheduledMs = intent?.getLongExtra(SmartAlarmReceiver.EXTRA_SCHEDULED_MS, System.currentTimeMillis())
            ?: System.currentTimeMillis()
        triggeredMs = System.currentTimeMillis()

        notificationHelper.ensureChannels()
        val dismissPi = PendingIntent.getBroadcast(
            this, 301,
            Intent(this, SmartAlarmReceiver::class.java).setAction(SmartAlarmReceiver.ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozePi = PendingIntent.getBroadcast(
            this, 302,
            Intent(this, SmartAlarmReceiver::class.java).setAction(SmartAlarmReceiver.ACTION_SNOOZE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("SleepMind Alarm: $activeLabel")
            .setContentText("Gentle wake-up volume ramping up...")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .addAction(0, "Snooze", snoozePi)
            .addAction(0, "Dismiss", dismissPi)
            .build()

        startForeground(NotificationHelper.ID_ALARM_ACTIVE, notification)
        startGradualRingtone(gradualSec)
        return START_NOT_STICKY
    }

    private fun startGradualRingtone(gradualSec: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
        originalAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        val targetVol = originalAlarmVolume.coerceAtLeast((maxVol * 0.65f).toInt().coerceAtLeast(1))

        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                isLooping = true
            }
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            play()
        }

        rampJob?.cancel()
        rampJob = scope.launch {
            val steps = (targetVol - 1).coerceAtLeast(1)
            val stepDelayMs = ((gradualSec * 1000L) / steps).coerceAtLeast(1500L)
            for (v in 2..targetVol) {
                delay(stepDelayMs)
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, v, 0)
            }
        }
    }

    private fun stopAlarmAndLog(snoozed: Boolean) {
        rampJob?.cancel()
        ringtone?.stop()
        if (originalAlarmVolume >= 0) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_ALARM, originalAlarmVolume, 0)
        }
        val dismissedAt = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            repository.recordAlarmHistory(
                AlarmHistoryEntry(
                    alarmId = activeAlarmId,
                    label = activeLabel,
                    scheduledEpochMs = activeScheduledMs,
                    triggeredEpochMs = triggeredMs,
                    dismissedEpochMs = dismissedAt,
                    snoozeCount = if (snoozed) 1 else 0
                )
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        rampJob?.cancel()
        ringtone?.stop()
        super.onDestroy()
    }
}
