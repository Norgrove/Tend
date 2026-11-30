package com.norgrove.tend.widget

import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.rules.Comeback
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.NextUp
import com.norgrove.tend.rules.Schedule
import com.norgrove.tend.rules.WeekStrip
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** What the Next up widget shows. With no [anchorId], there's no Done button. */
data class NextUpState(
    val label: String,
    val title: String,
    val line: String,
    val anchorId: Long?,
    val date: LocalDate,
    val spoken: String,
)

data class WidgetDay(
    val letter: String,
    val filled: Boolean,
    val isToday: Boolean,
    val heart: Boolean,
    /** Today's arc in twelfths, until the day fills. */
    val arcStep: Int,
)

data class WeekState(val days: List<WidgetDay>, val spoken: String)

/** The widgets' view of the day, from the same rules as Today. Pure, so it's tested directly. */
object WidgetStates {
    fun nextUp(snap: TendSnapshot, now: LocalDateTime, zone: ZoneId): NextUpState {
        val today = now.toLocalDate()
        val anchors = snap.anchors.map { it.toSpec() }
        val events = snap.activities.map { it.toEvent(zone) }
        when (val next = NextUp.pick(Schedule.on(today, anchors, events), now)) {
            is NextUp.Anchor -> {
                val a = next.item.anchor
                val line = Copy.widgetLine(a)
                return NextUpState(next.label, a.name, line, a.id, today, "${next.label}: ${a.name}. $line")
            }
            else -> {
                // Never an empty state: once today is done, tomorrow's first anchor, with no button.
                val tomorrow = today.plusDays(1)
                val first = Schedule.on(tomorrow, anchors, events).firstOrNull { it.isToDo }?.anchor
                return if (first != null) {
                    val label = Copy.tomorrowLabel(first)
                    val line = Copy.widgetLine(first)
                    NextUpState(label, first.name, line, null, tomorrow, "$label: ${first.name}. $line")
                } else {
                    NextUpState("", Copy.ALL_DONE, Copy.ALL_DONE_LINE, null, today, "${Copy.ALL_DONE}. ${Copy.ALL_DONE_LINE}")
                }
            }
        }
    }

    fun week(snap: TendSnapshot, now: LocalDateTime, zone: ZoneId): WeekState {
        val today = now.toLocalDate()
        val anchors = snap.anchors.map { it.toSpec() }
        val events = snap.activities.map { it.toEvent(zone) }
        val started = snap.profile?.startedOn ?: today
        val comeback = Comeback.isComebackDay(today, anchors, events, started)
        val countable = Schedule.countable(Schedule.on(today, anchors, events))
        val progress = if (countable.isEmpty()) 0f else countable.count { it.isDone }.toFloat() / countable.size
        val discs = WeekStrip.week(today, anchors, events, started, comeback)
        val days = discs.map {
            WidgetDay(
                letter = it.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.UK),
                filled = it.filled,
                isToday = it.isToday,
                heart = it.heart,
                arcStep = if (it.isToday) (progress * 12).roundToInt().coerceIn(0, 12) else 0,
            )
        }
        val filled = discs.filter { it.filled && !it.isToday }.map { it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK) }
        val todayDisc = discs.first { it.isToday }
        val todayPart = when {
            todayDisc.heart -> "today, back at it"
            todayDisc.filled -> "today done"
            else -> "today in progress"
        }
        val done = when (filled.size) {
            0 -> null
            1 -> "${filled.single()} done"
            else -> filled.dropLast(1).joinToString(", ") + " and ${filled.last()} done"
        }
        return WeekState(days, "This week: " + listOfNotNull(done, todayPart).joinToString(", "))
    }

    /** How many cards show behind the capture card, as depth: none, one or two. Never a count. */
    fun depth(waiting: Int): Int = waiting.coerceIn(0, 2)
}
