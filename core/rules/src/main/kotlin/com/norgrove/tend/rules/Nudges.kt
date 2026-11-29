package com.norgrove.tend.rules

import java.time.LocalDateTime
import java.time.LocalTime

data class Nudge(val anchorId: Long, val at: LocalDateTime, val title: String, val text: String)

/** At most one nudge per anchor, at its cue time, if it's not done. Never in quiet hours. */
object Nudges {
    val QUIET_FROM: LocalTime = LocalTime.of(22, 30)
    val QUIET_UNTIL: LocalTime = LocalTime.of(7, 0)

    fun isQuiet(t: LocalTime): Boolean = !t.isBefore(QUIET_FROM) || t.isBefore(QUIET_UNTIL)

    fun plan(day: List<ScheduledAnchor>, now: LocalDateTime): List<Nudge> = day
        .filter { it.isToDo && !it.tonight }
        .mapNotNull { item ->
            val time = item.anchor.cueTime ?: return@mapNotNull null
            val at = item.date.atTime(time)
            if (!at.isAfter(now) || isQuiet(time)) return@mapNotNull null
            Nudge(item.anchor.id, at, item.anchor.name, Copy.nudgeLine(item.anchor))
        }
}
