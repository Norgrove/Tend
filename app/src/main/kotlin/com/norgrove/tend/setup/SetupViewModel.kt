package com.norgrove.tend.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.health.SleepAccess
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.work.DayRefresher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** First-run setup: Hello, your week, your anchors, sleep access, you're set. */
@HiltViewModel
class SetupViewModel @Inject constructor(
    private val repo: TendRepository,
    private val sleep: SleepReader,
    private val refresher: DayRefresher,
) : ViewModel() {
    companion object {
        const val STEPS = 5
    }

    private val _step = MutableStateFlow(0)
    val step: StateFlow<Int> = _step.asStateFlow()

    val week: StateFlow<List<DayPattern>> = repo.week().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val anchors: StateFlow<List<Anchor>> = repo.anchors().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val name: StateFlow<String> = MutableStateFlow(com.norgrove.tend.data.Seed.NAME)

    private val _sleep = MutableStateFlow(SleepAccess.NOT_GRANTED)
    val sleepAccess: StateFlow<SleepAccess> = _sleep.asStateFlow()

    init {
        viewModelScope.launch {
            repo.seedIfEmpty()
            _sleep.value = sleep.access()
        }
    }

    fun next() {
        _step.value = (_step.value + 1).coerceAtMost(STEPS - 1)
    }

    fun back() {
        _step.value = (_step.value - 1).coerceAtLeast(0)
    }

    fun saveDay(day: DayPattern) = viewModelScope.launch { repo.saveWeek(listOf(day)) }

    fun onSleepResult() = viewModelScope.launch {
        _sleep.value = sleep.access()
        next()
    }

    fun finish(onFinished: () -> Unit) = viewModelScope.launch {
        repo.completeSetup()
        runCatching { refresher.refresh() }
        onFinished()
    }
}
