package com.norgrove.tend.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.backup.Backup
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.health.SleepAccess
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.notify.NudgeScheduler
import com.norgrove.tend.rules.RampState
import com.norgrove.tend.work.DayRefresher
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUi(
    val week: List<DayPattern>,
    val ramp: RampState,
    val anchors: List<Anchor>,
    val nudgesOn: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: TendRepository,
    private val sleep: SleepReader,
    private val backup: Backup,
    private val nudges: NudgeScheduler,
    private val refresher: DayRefresher,
    private val claude: com.norgrove.tend.ai.ClaudeKey,
) : ViewModel() {
    val state: StateFlow<SettingsUi?> = combine(repo.week(), repo.ramp(), repo.anchors(), repo.profile()) { w, r, a, p ->
        SettingsUi(w, r, a, p?.nudgesOn ?: true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Off", or "On · about $0.04 this month". */
    val claudeLine: StateFlow<String> = combine(claude.on, repo.usage()) { on, u ->
        if (!on) "Off" else "On · ${com.norgrove.tend.ai.Spend.line(u?.costMicros ?: 0)} this month"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Off")

    private val _sleep = MutableStateFlow(SleepAccess.NOT_GRANTED)
    val sleepAccess: StateFlow<SleepAccess> = _sleep.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refreshSleep() {
        viewModelScope.launch { _sleep.value = sleep.access() }
    }

    fun onSleepGranted() {
        refreshSleep()
        viewModelScope.launch { runCatching { refresher.refresh() } }
    }

    fun setNudges(on: Boolean) = viewModelScope.launch {
        repo.setNudges(on)
        nudges.reschedule()
    }

    fun saveDay(day: DayPattern) = viewModelScope.launch { repo.saveWeek(listOf(day)) }

    fun export(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            val photos = java.io.File(context.filesDir, com.norgrove.tend.data.photos.ThoughtPhotos.DIR)
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { backup.exportZip(it, photos) }
            }
        }.isSuccess
        _message.value = if (ok) "Saved. Everything's in that one file." else "That didn't save. Try another place?"
    }

    fun import(uri: Uri) = viewModelScope.launch {
        val ok = runCatching {
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            }
            val photos = java.io.File(context.filesDir, com.norgrove.tend.data.photos.ThoughtPhotos.DIR)
            withContext(Dispatchers.IO) { backup.importAny(bytes, photos) }
            nudges.reschedule()
        }.isSuccess
        _message.value = if (ok) "All back in place." else "That file isn't one Tend can read."
    }

    fun messageShown() {
        _message.value = null
    }
}
