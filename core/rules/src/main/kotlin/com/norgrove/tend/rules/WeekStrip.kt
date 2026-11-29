package com.norgrove.tend.rules

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One disc in the week strip. Empty days just stay empty. */
data class DayDisc(
    val date: LocalDate,
    val filled: Boolean,
    val isToday: Boolean,
    val heart: Boolean,
)

object WeekStrip {
    fun week(today: LocalDate, anchors: List<AnchorSpec>, events: List<Event>, startedOn: LocalDate, comeback: Boolean): List<DayDisc> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L until 7L).map { i ->
            val date = monday.plusDays(i)
            val isToday = date == today
            val heart = isToday && comeback
            DayDisc(
                date = date,
                filled = !heart && !date.isAfter(today) && !date.isBefore(startedOn) && isFilled(date, anchors, events),
                isToday = isToday,
                heart = heart,
            )
        }
    }

    /** All of the day's scheduled anchors done. The smallest version counts in full; rest and swaps don't count against it. */
    fun isFilled(date: LocalDate, anchors: List<AnchorSpec>, events: List<Event>): Boolean {
        val countable = Schedule.countable(Schedule.on(date, anchors, events))
        return countable.isNotEmpty() && countable.all { it.isDone }
    }
}
