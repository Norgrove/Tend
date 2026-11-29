package com.norgrove.tend.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Via
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** "Done" on a nudge logs it, via the notification. */
@AndroidEntryPoint
class NudgeActionReceiver : BroadcastReceiver() {
    @Inject lateinit var repo: TendRepository

    companion object {
        private const val ACTION_DONE = "com.norgrove.tend.action.DONE"
        private const val EXTRA_ANCHOR = "anchor"
        private const val EXTRA_DATE = "date"

        fun doneIntent(context: Context, anchorId: Long, date: LocalDate) =
            Intent(context, NudgeActionReceiver::class.java)
                .setAction(ACTION_DONE)
                .putExtra(EXTRA_ANCHOR, anchorId)
                .putExtra(EXTRA_DATE, date.toString())
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DONE) return
        val anchorId = intent.getLongExtra(EXTRA_ANCHOR, -1)
        val date = intent.getStringExtra(EXTRA_DATE)?.let(LocalDate::parse) ?: return
        val pending = goAsync()
        scope.launch {
            try {
                repo.done(anchorId, date, via = Via.NOTIFICATION)
                Notifications.cancel(context, anchorId)
            } finally {
                pending.finish()
            }
        }
    }
}
