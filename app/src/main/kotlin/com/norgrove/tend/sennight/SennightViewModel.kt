package com.norgrove.tend.sennight

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Sennight
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

/** Where a sorted thought went, as shown on its card. */
@Immutable
data class SortedAs(val label: String)

/** Everything chosen so far in this Sennight. Nothing is saved until Finish, except sorting. */
@Immutable
data class SennightState(
    val step: Int = 0,
    val feel: String? = null,
    val packed: Set<Int> = emptySet(),
    val booked: Map<Long, LocalDate> = emptyMap(),
    val bookingFor: Long? = null,
    val upkeepDone: Set<Long> = emptySet(),
    val sorting: Boolean = false,
    val sorted: Map<Long, SortedAs> = emptyMap(),
    /** The thought whose choices are open, and which choice ("day" or "upkeep") is unfolded. */
    val choosingFor: Long? = null,
    val choosing: String? = null,
    val days: Map<Long, Set<DayOfWeek>> = emptyMap(),
    val wake: LocalTime = LocalTime.of(8, 0),
    val plannedSteps: Map<Long, LocalDate> = emptyMap(),
    val doneSteps: Set<Long> = emptySet(),
    val choosingStep: Long? = null,
    val pickedUp: Set<Long> = emptySet(),
    val stillOn: Set<Long> = emptySet(),
    /** Claude's suggestions for sorting, by thought, when Claude is on. */
    val suggestions: Map<Long, com.norgrove.tend.ai.SortSuggestion> = emptyMap(),
    val asking: Boolean = false,
    /** A short line when Claude couldn't help, or null. */
    val aiLine: String? = null,
    val reflection: com.norgrove.tend.ai.Reflection? = null,
    val reflectionKept: Boolean = false,
    /** What happened to the thought that came back: "Kept" or "Let go", or null. */
    val cameBack: String? = null,
)

@HiltViewModel
class SennightViewModel @Inject constructor(
    private val repo: TendRepository,
    private val clock: Clock,
    private val ai: com.norgrove.tend.ai.AiJobs,
    private val claude: com.norgrove.tend.ai.ClaudeKey,
) : ViewModel() {
    val claudeOn: Boolean get() = claude.on.value
    var plan: SennightPlan? by mutableStateOf(null)
        private set
    var state by mutableStateOf(SennightState())
        private set
    val note = TextFieldState()

    init {
        viewModelScope.launch {
            val p = SennightPlan.build(repo.snapshotNow(), repo.waitingThoughtsNow(), LocalDateTime.now(clock), clock.zone, repo.thoughtComingBack())
            plan = p
            state = state.copy(days = p.planned.associate { it.anchorId to it.days }, wake = p.wake.proposed)
        }
    }

    private fun update(f: SennightState.() -> SennightState) { state = state.f() }

    val step: Step get() = plan?.steps?.getOrNull(state.step) ?: Step.INTRO

    fun next(onFinished: () -> Unit) {
        val p = plan ?: return
        when {
            state.sorting -> update { copy(sorting = false, choosingFor = null, choosing = null) }
            step == Step.NEXT_WEEK -> finish { update { copy(step = step + 1) } }
            step == Step.SORTED -> onFinished()
            else -> update { copy(step = (step + 1).coerceAtMost(p.steps.lastIndex)) }
        }
    }

    fun back() = update {
        when {
            sorting -> copy(sorting = false, choosingFor = null, choosing = null)
            else -> copy(step = (step - 1).coerceAtLeast(0))
        }
    }

    fun pickFeel(f: String) = update { copy(feel = if (feel == f) null else f) }
    fun togglePacked(i: Int) = update { copy(packed = if (i in packed) packed - i else packed + i) }

    fun startBooking(id: Long) = update { copy(bookingFor = if (bookingFor == id) null else id) }
    fun book(id: Long, date: LocalDate) = update { copy(booked = booked + (id to date), bookingFor = null) }
    fun unbook(id: Long) = update { copy(booked = booked - id) }

    /** Ticking upkeep here counts it done today, straight away, like a tick anywhere else. */
    fun toggleUpkeep(id: Long) {
        val done = id !in state.upkeepDone
        update { copy(upkeepDone = if (done) upkeepDone + id else upkeepDone - id) }
        viewModelScope.launch { repo.tickUpkeep(id, repo.today(), done) }
    }

    fun startSorting() {
        update { copy(sorting = true) }
        if (claudeOn && state.suggestions.isEmpty()) askForSuggestions()
    }

    /** Claude suggests where each thought might go; Jake still taps each one. */
    private fun askForSuggestions() {
        val p = plan ?: return
        val waiting = p.thoughts.filter { it.id !in state.sorted }
        if (waiting.isEmpty()) return
        update { copy(asking = true, aiLine = null) }
        viewModelScope.launch {
            try {
                val s = ai.sort(waiting, p.nextMonday)
                update { copy(asking = false, suggestions = s.associateBy { it.id }) }
            } catch (e: com.norgrove.tend.ai.AiProblem) {
                update { copy(asking = false, aiLine = e.kind.line) }
            }
        }
    }

    /** Taking Claude's suggestion for one thought: the same as tapping that choice. */
    fun useSuggestion(t: Thought, s: com.norgrove.tend.ai.SortSuggestion, onSeason: (String) -> Unit) {
        val p = plan ?: return
        when (s.choice) {
            "day" -> DayOfWeek.entries.firstOrNull { Copy.weekday(it) == s.day }?.let { giveADay(t, p.nextMonday.plusDays((it.value - 1).toLong())) } ?: keep(t)
            "upkeep" -> makeUpkeep(t, (s.everyWeeks.coerceIn(1, 52)) * 7)
            "project" -> makeProject(t)
            "season" -> { makeSeason(t); onSeason(t.text) }
            "clear" -> clear(t)
            else -> keep(t)
        }
    }

    /** One observation and one gentle suggestion about the week, when asked. */
    fun askForReflection() {
        val p = plan ?: return
        update { copy(asking = true, aiLine = null) }
        viewModelScope.launch {
            try {
                val r = ai.reflect(p.summary, state.feel, note.text.toString(), sortedLine)
                update { copy(asking = false, reflection = r) }
            } catch (e: com.norgrove.tend.ai.AiProblem) {
                update { copy(asking = false, aiLine = e.kind.line) }
            }
        }
    }

    /** Kept with this week's check-in only if Jake chooses to. */
    fun keepReflection() {
        val r = state.reflection ?: return
        update { copy(reflectionKept = true) }
        viewModelScope.launch { repo.keepReflection(plan!!.weekStart, "${r.observation} ${r.suggestion}") }
    }
    fun choose(thoughtId: Long, what: String?) = update {
        copy(choosingFor = thoughtId, choosing = if (choosingFor == thoughtId && choosing == what) null else what)
    }

    fun giveADay(t: Thought, date: LocalDate) {
        sorted(t, Copy.weekday(date.dayOfWeek))
        viewModelScope.launch { repo.giveThoughtADay(t, date) }
    }

    fun makeUpkeep(t: Thought, everyDays: Int) {
        sorted(t, "Upkeep")
        viewModelScope.launch { repo.thoughtToUpkeep(t, everyDays) }
    }

    /** Waits for next week's Sennight. */
    fun keep(t: Thought) = sorted(t, "Next week")

    /** Kept in Thoughts, under Projects (phase 6). */
    fun keepForGood(t: Thought) {
        sorted(t, "Kept")
        viewModelScope.launch { repo.keepThought(t) }
    }

    /** The thought that came back: kept for a while longer. It rests before it can come back again. */
    fun keepComingBack() {
        val t = plan?.comingBack ?: return
        update { copy(cameBack = "Kept") }
        viewModelScope.launch { repo.thoughtCameBack(t.id) }
    }

    fun letComingBackGo() {
        val t = plan?.comingBack ?: return
        update { copy(cameBack = "Let go") }
        viewModelScope.launch { repo.thoughtCameBack(t.id); repo.letThoughtGo(t.id) }
    }

    fun makeProject(t: Thought) {
        sorted(t, "Up next")
        viewModelScope.launch { repo.thoughtToProject(t) }
    }

    fun makeSeason(t: Thought) {
        sorted(t, "A season")
        viewModelScope.launch { repo.thoughtToSeasonDone(t) }
    }

    // Projects: the next step given a day, or already done.

    fun chooseStep(stepId: Long) = update { copy(choosingStep = if (choosingStep == stepId) null else stepId) }

    fun planStep(s: com.norgrove.tend.data.db.Step, date: LocalDate) {
        update { copy(plannedSteps = plannedSteps + (s.id to date), choosingStep = null) }
        viewModelScope.launch { repo.planStep(s, date) }
    }

    fun stepAlreadyDone(s: com.norgrove.tend.data.db.Step) {
        update { copy(doneSteps = doneSteps + s.id, choosingStep = null) }
        viewModelScope.launch { repo.stepDone(s, true) }
    }

    fun pickBackUp(projectId: Long) {
        update { copy(pickedUp = pickedUp + projectId) }
        viewModelScope.launch { repo.setProjectState(projectId, com.norgrove.tend.rules.ProjectState.ACTIVE) }
    }

    fun stillOn(seasonId: Long) {
        update { copy(stillOn = stillOn + seasonId) }
        viewModelScope.launch { repo.confirmSeason(seasonId) }
    }

    fun clear(t: Thought) {
        sorted(t, Copy.CLEARED)
        viewModelScope.launch { repo.clearThought(t.id) }
    }

    private fun sorted(t: Thought, label: String) = update { copy(sorted = sorted + (t.id to SortedAs(label)), choosingFor = null, choosing = null) }

    fun toggleDay(anchorId: Long, d: DayOfWeek) = update {
        val now = days[anchorId].orEmpty()
        copy(days = days + (anchorId to if (d in now) now - d else now + d))
    }

    fun wakeEarlier() = update { copy(wake = maxOf(LocalTime.of(5, 0), wake.minusMinutes(15))) }
    fun wakeLater() = update { copy(wake = minOf(LocalTime.of(10, 0), wake.plusMinutes(15))) }

    fun choices(): Sennight.Choices {
        val p = plan!!
        return Sennight.Choices(
            packedAll = p.packing != null && state.packed.size == p.packing.items.size,
            booked = p.upkeep.filter { it.id in state.booked }.map { it.name },
            upkeepDone = p.upkeep.filter { it.id in state.upkeepDone }.map { it.name },
            givenADay = state.sorted.values.count { it.label in DayOfWeek.entries.map(Copy::weekday) },
            steps = p.projectSteps.filter { it.step.id in state.plannedSteps }.map { it.projectName },
            days = p.planned.map { it.name to state.days[it.anchorId].orEmpty() },
            wake = state.wake,
        )
    }

    val sortedLine: String get() = Sennight.sorted(choices())

    private fun finish(then: () -> Unit) {
        val p = plan ?: return
        viewModelScope.launch {
            state.booked.forEach { (id, date) ->
                val name = p.upkeep.first { it.id == id }.name
                repo.addLooseEnd(name, date, upkeepId = id)
            }
            repo.finishSennight(p.weekStart, state.feel, note.text.toString(), sortedLine, state.days, state.wake)
            then()
        }
    }

    /** The week in words, for "Talk it through". Only shared when Jake taps it. */
    fun shareText(): String {
        val p = plan!!
        return buildString {
            appendLine("My week, ${Sennight.weekRange(p.today)}")
            state.feel?.let { appendLine("It felt: ${it.lowercase()}") }
            p.summary.forEach { appendLine(it) }
            note.text.toString().trim().takeIf { it.isNotEmpty() }?.let { appendLine("What helped, and what got in the way: $it") }
            appendLine()
            appendLine("Next week: $sortedLine")
        }.trim()
    }
}
