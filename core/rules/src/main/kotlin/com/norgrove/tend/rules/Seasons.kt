package com.norgrove.tend.rules

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class SeasonKind(val label: String) { TIME_OFF("Time off"), BUSY("Busy"), AWAY("Away"), FRESH_START("Fresh start") }

/** A stretch of life with dates: "Sabbatical, April". */
data class SeasonSpec(
    val id: Long,
    val name: String,
    val kind: SeasonKind,
    val start: LocalDate,
    val end: LocalDate,
    /** Still a "maybe": Sennight asks once a month whether it's on. */
    val confirmed: Boolean = true,
) {
    fun covers(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
}

/**
 * How seasons change the plain rules. Time off makes every day a home day and holds the wake
 * time. Away pauses anchors. Busy asks for less, so the smallest version comes first.
 */
object Seasons {
    const val MENTION_WEEKS = 8L

    fun on(date: LocalDate, seasons: List<SeasonSpec>, kind: SeasonKind) = seasons.firstOrNull { it.kind == kind && it.covers(date) }

    fun pattern(base: WeekPattern, seasons: List<SeasonSpec>): WeekPattern {
        val timeOff = seasons.filter { it.kind == SeasonKind.TIME_OFF }
        if (timeOff.isEmpty()) return base
        return base.copy(homeOn = { d -> timeOff.any { it.covers(d) } })
    }

    fun evaluateRamp(ramp: RampState, pattern: WeekPattern, wakes: Map<LocalDate, LocalTime>, on: LocalDate, seasons: List<SeasonSpec>): WakeRamp.Decision =
        if (on(on, seasons, SeasonKind.TIME_OFF) != null) WakeRamp.Decision(ramp.copy(lastEvaluated = on), stepped = false)
        else WakeRamp.evaluate(ramp, pattern(pattern, seasons), wakes, on)

    /** Anchors as they stand around [date]: paused for the length of an away season. */
    fun anchors(anchors: List<AnchorSpec>, seasons: List<SeasonSpec>, date: LocalDate): List<AnchorSpec> {
        val away = on(date, seasons, SeasonKind.AWAY) ?: return anchors
        return anchors.map { a -> a.copy(awayFrom = away.start, awayUntil = away.end) }
    }

    fun isBusy(date: LocalDate, seasons: List<SeasonSpec>) = on(date, seasons, SeasonKind.BUSY) != null

    /** "Sabbatical starts in 3 weeks.", for a season starting within about eight weeks. */
    fun comingUp(today: LocalDate, seasons: List<SeasonSpec>): String? {
        val next = seasons.filter { it.start.isAfter(today) && ChronoUnit.DAYS.between(today, it.start) <= MENTION_WEEKS * 7 + 3 }
            .minByOrNull { it.start } ?: return null
        val weeks = Math.round(ChronoUnit.DAYS.between(today, next.start) / 7.0)
        val time = when {
            weeks <= 0L -> "this week"
            weeks == 1L -> "next week"
            next.confirmed -> "in $weeks weeks"
            else -> "in about $weeks weeks"
        }
        return "${next.name} starts $time" + if (next.confirmed) "." else ", if it's still on."
    }

    /** "April", "February to March", "4 to 10 January". */
    fun when_(s: SeasonSpec): String {
        fun m(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, Locale.UK)
        val wholeMonths = s.start.dayOfMonth == 1 && s.end.dayOfMonth == s.end.lengthOfMonth()
        return when {
            wholeMonths && s.start.month == s.end.month && s.start.year == s.end.year -> m(s.start)
            wholeMonths -> "${m(s.start)} to ${m(s.end)}"
            s.start.month == s.end.month -> "${s.start.dayOfMonth} to ${s.end.dayOfMonth} ${m(s.end)}"
            else -> "${Copy.dayMonth(s.start)} to ${Copy.dayMonth(s.end)}"
        }
    }
}

/** "The shape of it": months along the bottom, a lane per season, each bar as a share of the axis. */
data class Timeline(val months: List<String>, val lanes: List<Lane>, val start: LocalDate, val end: LocalDate) {
    data class Bar(val start: Float, val end: Float, val done: Boolean = false)
    data class Lane(val label: String, val bars: List<Bar>)

    companion object {
        fun build(today: LocalDate, seasons: List<SeasonSpec>, until: LocalDate?, extra: List<Lane> = emptyList()): Timeline {
            val first = today.withDayOfMonth(1)
            val lastThing = (seasons.map { it.end } + listOfNotNull(until)).maxOrNull() ?: today
            val monthsNeeded = (ChronoUnit.MONTHS.between(first, lastThing.withDayOfMonth(1)) + 1).toInt().coerceIn(4, 12)
            val end = first.plusMonths(monthsNeeded.toLong()).minusDays(1)
            val total = ChronoUnit.DAYS.between(first, end).toFloat() + 1f
            fun at(d: LocalDate) = (ChronoUnit.DAYS.between(first, d).toFloat() / total).coerceIn(0f, 1f)
            val months = (0 until monthsNeeded).map { first.plusMonths(it.toLong()).month.getDisplayName(TextStyle.SHORT, Locale.UK) }
            val lanes = extra + seasons.filter { !it.end.isBefore(first) && !it.start.isAfter(end) }.sortedBy { it.start }
                .map { Lane(it.name, listOf(Bar(at(it.start), at(it.end.plusDays(1))))) }
            return Timeline(months, lanes, first, end)
        }

        /** A share of the axis for any date, for a project's own lane. */
        fun position(t: Timeline, d: LocalDate): Float {
            val total = ChronoUnit.DAYS.between(t.start, t.end).toFloat() + 1f
            return (ChronoUnit.DAYS.between(t.start, d).toFloat() / total).coerceIn(0f, 1f)
        }
    }
}
