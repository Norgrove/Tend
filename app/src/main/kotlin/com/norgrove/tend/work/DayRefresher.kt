package com.norgrove.tend.work

import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.notify.NudgeScheduler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Brings the day up to date: this morning's wake time, the Sunday wake-ramp check, and the
 * nudges. Run when the app opens, and hourly in the background.
 */
@Singleton
class DayRefresher @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val repo: TendRepository,
    private val sleep: SleepReader,
    private val nudges: NudgeScheduler,
) {
    private val lock = Mutex()

    suspend fun refresh() = lock.withLock {
        if (repo.snapshotNow().profile?.startedOn == null) return@withLock
        val today = repo.today()
        sleep.wakeTime(today, repo.zone, repo.now())?.let { repo.woke(today, it) }
        repo.evaluateRampIfDue()
        nudges.reschedule()
        WidgetTicker.schedule(context, repo)
    }
}
