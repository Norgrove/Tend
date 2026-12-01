package com.norgrove.tend.rules

import java.time.LocalDate
import java.time.LocalTime

/** Which anchors happen on a day, and where each one stands. */
object Schedule {
    /** "Tonight" swaps sit here in the day's order. */
    val TONIGHT: LocalTime = LocalTime.of(21, 0)

    /** Bedtime anchors ("get into bed") sort after everything with a clock time. */
    val BEDTIME: LocalTime = LocalTime.of(23, 30)

    private val stateKinds = setOf(EventKind.DONE, EventKind.UNDONE, EventKind.REST_DAY, EventKind.SWAPPED)

    private val order = compareBy<Event>({ it.at }, { it.seq })

    /** The latest state-changing event for this anchor on this day, if any. */
    fun latest(anchorId: Long, date: LocalDate, events: List<Event>): Event? =
        events.filter { it.anchorId == anchorId && it.forDate == date && it.kind in stateKinds }.maxWithOrNull(order)

    fun statusOf(anchor: AnchorSpec, date: LocalDate, events: List<Event>): AnchorStatus =
        when (val e = latest(anchor.id, date, events)) {
            null -> AnchorStatus.ToDo
            else -> when (e.kind) {
                EventKind.DONE -> AnchorStatus.Done(e.at, e.smallest)
                EventKind.REST_DAY -> AnchorStatus.Rested
                EventKind.SWAPPED ->
                    if (e.swapTo == null || e.swapTo == date) AnchorStatus.ToDo else AnchorStatus.SwappedAway(e.swapTo)
                else -> AnchorStatus.ToDo
            }
        }

    /** Every anchor on [date] in the order the day runs, done ones staying where they are. */
    fun on(date: LocalDate, anchors: List<AnchorSpec>, events: List<Event>): List<ScheduledAnchor> {
        val regular = anchors
            .filter { date.dayOfWeek in it.daysOn(date) && it.isActiveOn(date) }
            .map { a ->
                val last = latest(a.id, date, events)
                val tonight = last?.kind == EventKind.SWAPPED && last.swapTo == date
                // A "tonight" swap stays tonight even once it's done.
                val movedTonight = tonight || wasMovedTonight(a.id, date, events)
                ScheduledAnchor(a, date, statusOf(a, date, events), tonight = movedTonight)
            }

        // Anchors swapped here from another day, where that swap still stands.
        val regularIds = regular.map { it.anchor.id }.toSet()
        val swappedIn = events
            .filter { it.kind == EventKind.SWAPPED && it.swapTo == date && it.forDate != date && it.anchorId != null }
            .mapNotNull { e -> anchors.firstOrNull { it.id == e.anchorId }?.let { it to e } }
            .filter { (a, e) -> a.id !in regularIds && latest(a.id, e.forDate, events) == e }
            .distinctBy { it.first.id }
            .map { (a, _) -> ScheduledAnchor(a, date, statusOf(a, date, events), swappedIn = true) }

        return (regular + swappedIn).sortedWith(compareBy({ it.sortTime }, { it.anchor.sortOrder }, { it.anchor.id }))
    }

    private fun wasMovedTonight(anchorId: Long, date: LocalDate, events: List<Event>): Boolean {
        val mine = events.filter { it.anchorId == anchorId && it.forDate == date && it.kind in stateKinds }.sortedWith(order)
        val lastSwapIndex = mine.indexOfLast { it.kind == EventKind.SWAPPED }
        if (lastSwapIndex < 0 || mine[lastSwapIndex].swapTo != date) return false
        // Moved tonight and then ticked: keep it in the evening slot. Unticking after a tonight-swap keeps it too.
        return mine.drop(lastSwapIndex + 1).none { it.kind == EventKind.REST_DAY || it.kind == EventKind.SWAPPED }
    }

    /** Days that have at least one anchor that counts. */
    fun countable(day: List<ScheduledAnchor>): List<ScheduledAnchor> = day.filter { it.status.countsTowardDay }
}
