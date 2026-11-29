package com.norgrove.tend.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Hourly, in the background: reads the wake time once the watch has synced, runs the Sunday
 * wake-ramp check, and keeps the nudges planned across midnight. No polling beyond this.
 */
@HiltWorker
class HourlyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val refresher: DayRefresher,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { refresher.refresh() }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<HourlyWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("hourly", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
