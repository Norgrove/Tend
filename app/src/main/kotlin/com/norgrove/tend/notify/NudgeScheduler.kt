package com.norgrove.tend.notify

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.rules.Nudges
import com.norgrove.tend.rules.Schedule
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Plans today's nudges with the rules engine and hands them to WorkManager. */
@Singleton
class NudgeScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: TendRepository,
) {
    companion object {
        const val TAG = "nudge"
    }

    suspend fun reschedule() {
        SennightNudge.schedule(context, repo)
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)
        val snap = repo.snapshotNow()
        val profile = snap.profile
        if (profile?.nudgesOn != true || profile.startedOn == null) return
        val now = LocalDateTime.now(java.time.Clock.system(repo.zone))
        val day = Schedule.on(now.toLocalDate(), snap.anchorSpecsOn(now.toLocalDate()), snap.activities.map { it.toEvent(repo.zone) })
        Nudges.plan(day, now).forEach { n ->
            val request = OneTimeWorkRequestBuilder<NudgeWorker>()
                .setInitialDelay(Duration.between(now, n.at).toMillis(), TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        NudgeWorker.ANCHOR to n.anchorId,
                        NudgeWorker.DATE to n.at.toLocalDate().toString(),
                        NudgeWorker.TITLE to n.title,
                        NudgeWorker.TEXT to n.text,
                    ),
                )
                .addTag(TAG)
                .build()
            wm.enqueueUniqueWork("nudge-${n.anchorId}", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

/** Fires at the cue time. Checks again first: done since, quiet hours, or nudges turned off. */
@HiltWorker
class NudgeWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repo: TendRepository,
) : CoroutineWorker(context, params) {
    companion object {
        const val ANCHOR = "anchor"
        const val DATE = "date"
        const val TITLE = "title"
        const val TEXT = "text"
    }

    override suspend fun doWork(): Result {
        val anchorId = inputData.getLong(ANCHOR, -1)
        val date = inputData.getString(DATE)?.let(LocalDate::parse) ?: return Result.success()
        val now = LocalDateTime.now(java.time.Clock.system(repo.zone))
        if (date != now.toLocalDate() || Nudges.isQuiet(now.toLocalTime())) return Result.success()
        val snap = repo.snapshotNow()
        if (snap.profile?.nudgesOn != true) return Result.success()
        val item = Schedule.on(date, snap.anchorSpecsOn(date), snap.activities.map { it.toEvent(repo.zone) })
            .firstOrNull { it.anchor.id == anchorId } ?: return Result.success()
        if (!item.isToDo) return Result.success()
        Notifications.postNudge(applicationContext, anchorId, date, inputData.getString(TITLE).orEmpty(), inputData.getString(TEXT).orEmpty())
        return Result.success()
    }
}
