package com.norgrove.tend.rules

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The kind of day, from the week pattern. */
enum class DayType { OFFICE, HOME, WEEKEND }

data class DaySpec(
    val weekday: DayOfWeek,
    val type: DayType,
    /** Office days have a fixed wake time. Home days follow the ramp. */
    val fixedWake: LocalTime? = null,
    /** How the office day starts: "Cycle". */
    val commute: String? = null,
)

data class WeekPattern(
    val days: Map<DayOfWeek, DaySpec>,
    /** Days a time-off season turns into home days. */
    val homeOn: (LocalDate) -> Boolean = { false },
) {
    fun typeOf(date: LocalDate): DayType = spec(date).type

    fun spec(date: LocalDate): DaySpec {
        val base = days[date.dayOfWeek] ?: DaySpec(date.dayOfWeek, defaultType(date.dayOfWeek))
        return if (homeOn(date) && base.type == DayType.OFFICE) base.copy(type = DayType.HOME, fixedWake = null, commute = null) else base
    }

    private fun defaultType(d: DayOfWeek) =
        if (d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY) DayType.WEEKEND else DayType.HOME
}

data class RampState(
    val homeTarget: LocalTime,
    val goal: LocalTime = WakeRamp.GOAL,
    val lastStepped: LocalDate? = null,
    val lastEvaluated: LocalDate? = null,
)

/** An anchor: a habit tied to a cue. */
data class AnchorSpec(
    val id: Long,
    val name: String,
    /** The "When I…" phrase, without "When I": "finish lunch", "get into bed", "it's 22:30". */
    val cue: String,
    val cueTime: LocalTime?,
    val days: Set<DayOfWeek>,
    val smallest: String,
    val pausedUntil: LocalDate? = null,
    val sortOrder: Int = 0,
    val createdOn: LocalDate = LocalDate.MIN,
    /** Days chosen in Sennight for one week, keyed by that week's Monday. Other weeks use [days]. */
    val weekDays: Map<LocalDate, Set<DayOfWeek>> = emptyMap(),
    /** An away season: paused for its length. */
    val awayFrom: LocalDate? = null,
    val awayUntil: LocalDate? = null,
) {
    fun daysOn(date: LocalDate): Set<DayOfWeek> = weekDays[Sennight.weekStart(date)] ?: days

    fun isActiveOn(date: LocalDate): Boolean =
        !date.isBefore(createdOn) && (pausedUntil == null || !date.isBefore(pausedUntil)) &&
            !(awayFrom != null && awayUntil != null && !date.isBefore(awayFrom) && !date.isAfter(awayUntil))
}

enum class EventKind { DONE, UNDONE, WOKE, REST_DAY, SWAPPED }

/**
 * Something that happened. Never deleted: unticking writes UNDONE, and the latest
 * event for an anchor on a day decides its state.
 */
data class Event(
    val anchorId: Long?,
    val kind: EventKind,
    /** When it happened, local time. For WOKE, the wake time itself. */
    val at: LocalDateTime,
    /** The day this event is about. */
    val forDate: LocalDate = at.toLocalDate(),
    val smallest: Boolean = false,
    /** For SWAPPED: the day the anchor moved to. The same day means "tonight". */
    val swapTo: LocalDate? = null,
    /** For rows that aren't anchors, like "Set your watch to 7:30". */
    val ref: String? = null,
    /** Tie-break for events at the same instant: insertion order. */
    val seq: Long = 0,
)

/** The state of one anchor on one day. */
sealed interface AnchorStatus {
    data object ToDo : AnchorStatus
    data class Done(val at: LocalDateTime, val smallest: Boolean) : AnchorStatus
    data object Rested : AnchorStatus
    data class SwappedAway(val to: LocalDate) : AnchorStatus

    /** Rest days and swaps are part of the plan: they never count against a day. */
    val countsTowardDay: Boolean get() = this is ToDo || this is Done
}

/** An anchor as it stands on a given day. */
data class ScheduledAnchor(
    val anchor: AnchorSpec,
    val date: LocalDate,
    val status: AnchorStatus,
    /** Moved to tonight with "Swap to another day → Tonight". */
    val tonight: Boolean = false,
    /** Moved here from another day. */
    val swappedIn: Boolean = false,
) {
    val isDone: Boolean get() = status is AnchorStatus.Done
    val isToDo: Boolean get() = status is AnchorStatus.ToDo

    /** When it happens today, for ordering. Bedtime anchors and "tonight" sort to the end of the day. */
    val sortTime: LocalTime
        get() = when {
            tonight -> Schedule.TONIGHT
            anchor.cueTime != null -> anchor.cueTime
            Cues.isBedtime(anchor.cue) -> Schedule.BEDTIME
            else -> Schedule.TONIGHT
        }

    /** True when the time is a placeholder, so the screen says "tonight" instead of a clock time. */
    val isEvening: Boolean get() = tonight || anchor.cueTime == null
}
