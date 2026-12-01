package com.norgrove.tend.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.work.DayRefresher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

/** Moments that earn a second, softer haptic and some motion. */
enum class TodayEffect { LAST_OF_DAY, COMEBACK }

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val repo: TendRepository,
    private val refresher: DayRefresher,
    private val clock: Clock,
) : ViewModel() {
    private val smallestChosen = MutableStateFlow<Set<Long>>(emptySet())
    private val optimistic = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

    /** Writes still on their way, per anchor. A tap stays optimistic until all of its writes land. */
    private val inFlight = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val writes = Mutex()
    private val effects = Channel<TodayEffect>(Channel.BUFFERED)
    val effectFlow = effects.receiveAsFlow()

    private var latestSnapshot: TendSnapshot? = null

    /** The clock, ticking on the minute, so greetings and labels move on by themselves. */
    private val minutes = flow {
        while (true) {
            val now = LocalDateTime.now(clock)
            emit(now)
            delay((60 - now.second) * 1000L + 50)
        }
    }

    val state: StateFlow<TodayUi?> = combine(repo.snapshot(), minutes, smallestChosen, optimistic, inFlight) { snap, now, chosen, pending, writing ->
        latestSnapshot = snap
        // Drop optimistic taps once every write has landed and the database agrees.
        val settled = pending.filter { (id, done) -> (writing[id] ?: 0) == 0 && isDone(snap, id, now) == done }
        val stillPending = pending - settled.keys
        if (settled.isNotEmpty()) {
            // Atomically, and only if no newer tap replaced the entry meanwhile.
            optimistic.update { m -> m.filterNot { (id, done) -> settled[id] == done && (inFlight.value[id] ?: 0) == 0 } }
        }
        TodayBuilder.build(snap, now, repo.zone, chosen, stillPending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun isDone(snap: TendSnapshot, anchorId: Long, now: LocalDateTime): Boolean =
        TodayBuilder.build(snap, now, repo.zone).let { ui ->
            ui.rows.any { it is RowUi.Anchor && it.anchorId == anchorId && it.done }
        }

    fun refresh() {
        viewModelScope.launch { runCatching { refresher.refresh() } }
    }

    private fun today(): LocalDate = LocalDate.now(clock)

    /** Tapping a row's ring. */
    fun toggle(anchorId: Long) {
        val ui = state.value ?: return
        val row = ui.rows.firstOrNull { it is RowUi.Anchor && it.anchorId == anchorId } as? RowUi.Anchor
        val shownDone = row?.done ?: false
        // A tap still on its way decides, so fast taps alternate even before the screen catches up.
        var target = false
        optimistic.update { m ->
            target = !(m[anchorId] ?: shownDone)
            m + (anchorId to target)
        }
        setDone(anchorId, target, smallest = false)
    }

    /** The hero's Done: the smallest version if it was chosen. */
    fun heroDone(anchorId: Long) {
        val busy = latestSnapshot?.let { com.norgrove.tend.rules.Seasons.isBusy(today(), it.seasonSpecs()) } ?: false
        val smallest = (anchorId in smallestChosen.value) != busy
        setDone(anchorId, true, smallest)
        smallestChosen.update { it - anchorId }
    }

    /** "10 min version": the cue cross-fades. Choosing it again goes back. */
    fun toggleSmallest(anchorId: Long) = smallestChosen.update { if (anchorId in it) it - anchorId else it + anchorId }

    /** From the sheet: the smallest version, done in full. */
    fun doSmallest(anchorId: Long) = setDone(anchorId, true, smallest = true)

    private fun setDone(anchorId: Long, done: Boolean, smallest: Boolean) {
        val before = state.value
        optimistic.update { it + (anchorId to done) }
        if (done && before != null) {
            val snap = latestSnapshot
            if (snap != null) {
                val after = TodayBuilder.build(snap, LocalDateTime.now(clock), repo.zone, optimistic = optimistic.value)
                when {
                    after.comeback && !before.comeback -> effects.trySend(TodayEffect.COMEBACK)
                    after.dayFilled && !before.dayFilled -> effects.trySend(TodayEffect.LAST_OF_DAY)
                }
            }
        }
        inFlight.update { it + (anchorId to (it[anchorId] ?: 0) + 1) }
        viewModelScope.launch {
            try {
                writes.withLock {
                    if (done) repo.done(anchorId, today(), smallest) else repo.undone(anchorId, today())
                }
            } finally {
                inFlight.update { m -> (m[anchorId] ?: 1).minus(1).let { if (it <= 0) m - anchorId else m + (anchorId to it) } }
            }
        }
    }

    fun restDay(anchorId: Long) = write { repo.restDay(anchorId, today()) }

    fun swap(anchorId: Long, to: LocalDate) = write { repo.swap(anchorId, today(), to) }

    /** Undoing a rest day or a swap: back to a plain to-do. */
    fun bringBack(anchorId: Long) = write { repo.undone(anchorId, today()) }

    /** Ticks a ref row. A loose end that's an upkeep booking ticks its upkeep too. */
    fun toggleWatch(ref: String, done: Boolean) = write {
        val snap = latestSnapshot
        val end = snap?.looseEnds?.firstOrNull { com.norgrove.tend.rules.LooseEnds.ref(it.id) == ref }
        val step = snap?.steps?.firstOrNull { com.norgrove.tend.rules.Projects.ref(it.id) == ref }
        when {
            step != null -> repo.stepDone(step, done)
            end != null -> repo.tickLooseEnd(end, done)
            else -> repo.setRef(ref, today(), done)
        }
    }

    fun sheetFor(anchorId: Long): SheetUi? =
        latestSnapshot?.let { TodayBuilder.sheet(it, anchorId, LocalDateTime.now(clock), repo.zone) }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { writes.withLock { block() } }
    }
}
