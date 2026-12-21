package com.sleepmind.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.sleepmind.notifications.NotificationHelper
import com.sleepmind.notifications.ReminderWorker
import com.sleepmind.tracking.TrackingScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SleepMindApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var trackingScheduler: TrackingScheduler
    @Inject lateinit var notificationHelper: NotificationHelper

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannels()
        trackingScheduler.registerRuntimeScreenReceiver()
        trackingScheduler.schedulePeriodicTracking()
        ReminderWorker.schedule(this)
    }
}
