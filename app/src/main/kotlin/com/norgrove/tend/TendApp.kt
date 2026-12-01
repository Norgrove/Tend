package com.norgrove.tend

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.notify.Notifications
import com.norgrove.tend.widget.TendWidgets
import com.norgrove.tend.work.HourlyWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TendApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var repo: TendRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        HourlyWorker.schedule(this)
        // The widgets follow the data: any Done, swap or saved thought, wherever it came from.
        scope.launch {
            combine(repo.snapshot(), repo.waitingThoughts()) { snap, thoughts -> snap to thoughts.size }
                .drop(1)
                .debounce(250)
                .collect { TendWidgets.updateAll(this@TendApp) }
        }
        scope.launch { TendWidgets.publishPreviews(this@TendApp) }
    }
}
