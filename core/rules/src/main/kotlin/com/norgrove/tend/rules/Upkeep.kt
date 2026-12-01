package com.norgrove.tend.rules

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** One action that repeats on a schedule: "Haircut, every 6 weeks". */
data class UpkeepSpec(
    val id: Long,
    val name: String,
    val everyDays: Int,
    /** When it was last done before Tend knew about it (from setup). Ticks in the log come after. */
    val lastDone: LocalDate?,
    /** Something to book ahead, like a haircut: Sennight offers Book instead of a tick. */
    val needsBooking: Boolean = false,
    val sortOrder: Int = 0,
    val createdOn: LocalDate = LocalDate.MIN,
)

/**
 * Upkeep: due = last done + interval. It shows up a week before it's due and is never
 * overdue: once the day has passed it's simply "due now".
 */
object Upkeep {
    const val WINDOW_DAYS = 7L

    fun ref(id: Long) = "upkeep:$id"

    /** The latest day it was done: the seed date, or the newest tick that still stands. */
    fun lastDone(u: UpkeepSpec, events: List<Event>): LocalDate? {
        val ticked = Refs.doneDates(ref(u.id), events).maxOrNull()
        return listOfNotNull(u.lastDone, ticked).maxOrNull()
    }

    fun dueOn(u: UpkeepSpec, events: List<Event>): LocalDate =
        lastDone(u, events)?.plusDays(u.everyDays.toLong()) ?: u.createdOn

    fun inWindow(u: UpkeepSpec, events: List<Event>, today: LocalDate): Boolean =
        !today.isBefore(dueOn(u, events).minusDays(WINDOW_DAYS))

    /** Due on or before [day], for Sennight's look at the week ahead. */
    fun dueBy(u: UpkeepSpec, events: List<Event>, day: LocalDate): Boolean = !dueOn(u, events).isAfter(day)

    /** "Today", "Due tomorrow", "Due Friday", "Due next week", "Due 1 January", "Due now". */
    fun dueLabel(u: UpkeepSpec, events: List<Event>, today: LocalDate): String {
        val due = dueOn(u, events)
        val weekEnd = Sennight.dayOf(today)
        return when {
            due == today -> "Today"
            due.isBefore(today) -> "Due now"
            due == today.plusDays(1) && !due.isAfter(weekEnd) -> "Due tomorrow"
            !due.isAfter(weekEnd) -> "Due ${due.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)}"
            !due.isAfter(weekEnd.plusWeeks(1)) -> "Due next week"
            else -> "Due ${Copy.dayMonth(due)}"
        }
    }

    /** "Due next week · last one 26 October". */
    fun detail(u: UpkeepSpec, events: List<Event>, today: LocalDate): String {
        val last = lastDone(u, events)
        val label = dueLabel(u, events, today)
        return if (last == null) label else "$label · last one ${Copy.dayMonth(last)}"
    }

    /** "Every 6 weeks · due next week", for the routine on Week. */
    fun routineLine(u: UpkeepSpec, events: List<Event>, today: LocalDate): String =
        "${interval(u.everyDays)} · ${dueLabel(u, events, today).replaceFirstChar(Char::lowercase)}"

    fun interval(days: Int): String = when {
        days == 1 -> "Every day"
        days == 7 -> "Every week"
        days % 7 == 0 -> "Every ${days / 7} weeks"
        else -> "Every $days days"
    }
}

/** Ticks for things that aren't anchors (upkeep, loose ends), kept by a ref in the activity log. */
object Refs {
    private val order = compareBy<Event>({ it.at }, { it.seq })

    /** Days where the latest DONE/UNDONE for [ref] is DONE. */
    fun doneDates(ref: String, events: List<Event>): Set<LocalDate> =
        events.filter { it.ref == ref && (it.kind == EventKind.DONE || it.kind == EventKind.UNDONE) }
            .groupBy { it.forDate }
            .filterValues { day -> day.maxWithOrNull(order)?.kind == EventKind.DONE }
            .keys

    fun isDone(ref: String, events: List<Event>): Boolean =
        events.filter { it.ref == ref && (it.kind == EventKind.DONE || it.kind == EventKind.UNDONE) }
            .maxWithOrNull(order)?.kind == EventKind.DONE
}

/** A one-off thing given a day in Sennight: it shows on Today that day. */
data class LooseEnd(
    val id: Long,
    val text: String,
    val date: LocalDate,
    /** Set when it's an upkeep booking: ticking it ticks the upkeep too. */
    val upkeepId: Long? = null,
)

object LooseEnds {
    fun ref(id: Long) = "task:$id"

    fun on(date: LocalDate, all: List<LooseEnd>): List<LooseEnd> = all.filter { it.date == date }

    fun isDone(end: LooseEnd, events: List<Event>): Boolean = Refs.isDone(ref(end.id), events)
}
