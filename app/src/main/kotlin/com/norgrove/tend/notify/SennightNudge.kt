package com.norgrove.tend.notify

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.rules.Nudges
import com.norgrove.tend.rules.Sennight
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** The one Sunday notification: Sennight at 17:00, unless it's already done this week. */
object SennightNudge {
    private const val WORK = "sennight"

    suspend fun schedule(context: Context, repo: TendRepository) {
        val wm = WorkManager.getInstance(context)
        val profile = repo.snapshotNow().profile
        val now = LocalDateTime.now(java.time.Clock.system(repo.zone))
        val at = Sennight.dayOf(now.toLocalDate()).atTime(Sennight.NUDGE_AT)
        val done = repo.checkIn(Sennight.weekStart(now.toLocalDate())).first() != null
        if (profile?.nudgesOn != true || profile.startedOn == null || done || !now.isBefore(at)) {
            if (done) wm.cancelUniqueWork(WORK)
            return
        }
        val request = OneTimeWorkRequestBuilder<SennightWorker>()
            .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }
}

@HiltWorker
class SennightWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repo: TendRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val now = LocalDateTime.now(java.time.Clock.system(repo.zone))
        val today = now.toLocalDate()
        if (today != Sennight.dayOf(today) || Nudges.isQuiet(now.toLocalTime())) return Result.success()
        if (repo.snapshotNow().profile?.nudgesOn != true) return Result.success()
        if (repo.checkIn(Sennight.weekStart(today)).first() != null) return Result.success()
        val waiting = repo.waitingThoughtCount()
        val text = if (waiting > 0) "About fifteen minutes, and ${com.norgrove.tend.rules.Copy.countOf(waiting, "thought")} to sort." else "About fifteen minutes."
        Notifications.postSennight(applicationContext, "Your Sennight", text)
        return Result.success()
    }
}
