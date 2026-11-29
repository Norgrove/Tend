package com.norgrove.tend.rules

import java.time.LocalDateTime

/** What the hero card shows. */
sealed interface NextUp {
    data class Anchor(val item: ScheduledAnchor, val label: String) : NextUp
    data object AllDone : NextUp
    data object Empty : NextUp

    companion object {
        /** The first anchor today that's not done, rested or swapped, in cue-time order. */
        fun pick(day: List<ScheduledAnchor>, now: LocalDateTime): NextUp {
            if (Schedule.countable(day).isEmpty()) return if (day.isEmpty()) Empty else AllDone
            val next = day.firstOrNull { it.isToDo } ?: return AllDone
            return Anchor(next, label(next, now))
        }

        fun label(item: ScheduledAnchor, now: LocalDateTime): String {
            val time = item.anchor.cueTime
            return when {
                item.isEvening -> "Next up · tonight"
                time != null && now.toLocalTime().isBefore(time) -> "Next up · ${Copy.time(time)}"
                else -> "Next up"
            }
        }
    }
}
