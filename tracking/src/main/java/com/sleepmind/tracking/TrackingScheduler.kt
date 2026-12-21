package com.sleepmind.tracking

import android.content.Context
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.sleepmind.database.repository.SleepRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackingScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: SleepRepository
) {
    companion object {
        const val PERIODIC_WORK_NAME = "sleepmind_passive_tracking_periodic"
        const val IMMEDIATE_WORK_NAME = "sleepmind_passive_tracking_now"
    }

    private var screenReceiver: ScreenStateReceiver? = null

    fun schedulePeriodicTracking() {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(false)
            .build()

        val request = PeriodicWorkRequestBuilder<SleepTrackingWorker>(2, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateAnalysis() {
        val request = OneTimeWorkRequestBuilder<SleepTrackingWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun registerRuntimeScreenReceiver() {
        if (screenReceiver != null) return
        val receiver = ScreenStateReceiver(repository)
        val filter = ScreenStateReceiver.buildIntentFilter()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        screenReceiver = receiver
    }
}
