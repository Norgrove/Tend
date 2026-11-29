package com.norgrove.tend.habit

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.rules.Cues
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    var loaded by mutableStateOf(false)
        private set
    var editing: Anchor? by mutableStateOf(null)
        private set
    var cue by mutableStateOf("finish lunch")
    var cueTime: LocalTime? by mutableStateOf(LocalTime.of(12, 30))
    var days by mutableStateOf(setOf<DayOfWeek>())
    val action = TextFieldState()
    val smallest = TextFieldState()

    fun load(anchorId: Long) {
        if (loaded) return
        viewModelScope.launch { show(if (anchorId != 0L) repo.anchor(anchorId) else null) }
    }

    /** Fills the form from an anchor, or with a fresh one. */
    fun show(a: Anchor?) {
        if (a != null) {
            editing = a
            cue = a.cue
            cueTime = a.cueTime
            days = a.days
            action.setTextAndPlaceCursorAtEnd(a.action.ifBlank { a.name.replaceFirstChar(Char::lowercase) })
            smallest.setTextAndPlaceCursorAtEnd(a.smallest)
        } else {
            cue = Cues.presets[1]
            cueTime = Cues.presetTimes[cue]
            days = emptySet()
        }
        loaded = true
    }

    /** The cue chips: the presets, plus this anchor's own cue if it isn't one of them. */
    val cueChoices: List<String>
        get() = buildList {
            addAll(Cues.presets)
            editing?.cue?.let { if (it !in Cues.presets && Cues.timeOf(it) == null) add(it) }
        }

    fun pickPreset(c: String) {
        cue = c
        cueTime = Cues.presetTimes[c] ?: editing?.takeIf { it.cue == c }?.cueTime
    }

    fun pickTime(t: LocalTime) {
        cue = Cues.forTime(t)
        cueTime = t
    }

    fun toggleDay(d: DayOfWeek) {
        days = if (d in days) days - d else days + d
    }

    val canSave: Boolean get() = action.text.isNotBlank() && days.isNotEmpty()

    fun save(onSaved: () -> Unit) {
        val act = action.text.toString().trim()
        val small = smallest.text.toString().trim()
        val current = editing
        // New habits are named after what you'll do. An existing name stays unless the action changed.
        val name = if (current != null && current.action == act) current.name else act.replaceFirstChar(Char::uppercase)
        val anchor = (current ?: Anchor(name = name, cue = cue, cueTime = cueTime, days = days, smallest = small, pausedUntil = null, sortOrder = 0))
            .copy(name = name, cue = cue, cueTime = cueTime, days = days, smallest = small, action = act)
        viewModelScope.launch {
            repo.saveAnchor(anchor)
            onSaved()
        }
    }
}
