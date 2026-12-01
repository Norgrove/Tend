package com.norgrove.tend.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.rules.Schedule
import com.norgrove.tend.widget.TendWidgets
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Refreshes the widgets when an anchor's time arrives (its label changes) and just after midnight. */
object WidgetTicker {
    suspend fun schedule(context: Context, repo: TendRepository) {
        val now = LocalDateTime.now(java.time.Clock.system(repo.zone))
        val snap = repo.snapshotNow()
        val day = Schedule.on(now.toLocalDate(), snap.anchorSpecsOn(now.toLocalDate()), snap.activities.map { it.toEvent(repo.zone) })
        val nextCue = day.mapNotNull { it.anchor.cueTime?.let { t -> now.toLocalDate().atTime(t) } }.filter { it.isAfter(now) }.minOrNull()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay().plusMinutes(1)
        val at = nextCue ?: midnight
        val request = OneTimeWorkRequestBuilder<WidgetTickWorker>()
            .setInitialDelay(Duration.between(now, at).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("widget-tick", ExistingWorkPolicy.REPLACE, request)
    }
}

@HiltWorker
class WidgetTickWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repo: TendRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        TendWidgets.updateAll(applicationContext)
        WidgetTicker.schedule(applicationContext, repo)
        return Result.success()
    }
}
