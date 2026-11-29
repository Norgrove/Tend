package com.norgrove.tend.rules

import java.time.LocalDate

/**
 * After two or more scheduled days in a row with nothing done, the next Done brings
 * the comeback card for the rest of that day. No counters, no resets.
 */
object Comeback {
    const val EMPTY_DAYS = 2

    /** How far back to look before giving up; the answer is the same past this point. */
    private const val LOOKBACK_DAYS = 60L

    fun isComebackDay(today: LocalDate, anchors: List<AnchorSpec>, events: List<Event>, startedOn: LocalDate): Boolean {
        val todayDone = Schedule.on(today, anchors, events).any { it.isDone }
        if (!todayDone) return false

        var empty = 0
        var day = today.minusDays(1)
        val stop = today.minusDays(LOOKBACK_DAYS)
        while (!day.isBefore(startedOn) && day.isAfter(stop)) {
            val scheduled = Schedule.on(day, anchors, events)
            val countable = Schedule.countable(scheduled)
            when {
                scheduled.any { it.isDone } -> break
                // Nothing planned, or everything rested or moved: part of the plan, not a gap.
                countable.isEmpty() -> Unit
                else -> {
                    empty++
                    if (empty >= EMPTY_DAYS) return true
                }
            }
            day = day.minusDays(1)
        }
        return false
    }
}
