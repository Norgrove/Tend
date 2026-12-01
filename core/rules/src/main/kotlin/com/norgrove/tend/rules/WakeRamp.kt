package com.norgrove.tend.rules

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * The wake ramp. Office days are fixed. On home weekdays the target moves 30 minutes
 * earlier after 4 good mornings out of the last 5, never earlier than the goal and
 * never later on its own. Evaluated on Sunday night.
 */
object WakeRamp {
    val GOAL: LocalTime = LocalTime.of(6, 30)
    val START: LocalTime = LocalTime.of(8, 0)
    const val STEP_MINUTES = 30L
    const val GOOD_WINDOW_MINUTES = 15L
    const val WEEKEND_WINDOW_MINUTES = 60L
    const val SAMPLE = 5
    const val NEEDED = 4

    /** How far back to look for the five home weekdays. */
    const val LOOKBACK_DAYS = 21L

    /** Sunday evaluation runs from this time. */
    val EVALUATE_FROM: LocalTime = LocalTime.of(20, 0)

    data class Decision(val state: RampState, val stepped: Boolean)

    fun targetFor(date: LocalDate, pattern: WeekPattern, ramp: RampState): LocalTime {
        val spec = pattern.spec(date)
        return when (spec.type) {
            DayType.OFFICE -> spec.fixedWake ?: GOAL
            DayType.HOME, DayType.WEEKEND -> ramp.homeTarget
        }
    }

    fun isHomeWeekday(date: LocalDate, pattern: WeekPattern): Boolean =
        pattern.typeOf(date) == DayType.HOME && date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY

    /** A good morning: up by the target plus 15 minutes (an hour at weekends). Earlier is always fine. */
    fun isGoodMorning(date: LocalDate, wake: LocalTime, pattern: WeekPattern, ramp: RampState): Boolean {
        val window = if (pattern.typeOf(date) == DayType.WEEKEND) WEEKEND_WINDOW_MINUTES else GOOD_WINDOW_MINUTES
        val latest = targetFor(date, pattern, ramp).plusMinutes(window)
        return !wake.isAfter(latest)
    }

    /** The home weekdays the next evaluation looks at, newest first, and how many were good mornings. */
    data class Sample(val mornings: Int, val good: Int)

    fun sample(ramp: RampState, pattern: WeekPattern, wakes: Map<LocalDate, LocalTime>, on: LocalDate): Sample {
        val s = sampleOf(ramp, pattern, wakes, on)
        return Sample(s.size, s.count { (d, t) -> isGoodMorning(d, t, pattern, ramp) })
    }

    private fun sampleOf(ramp: RampState, pattern: WeekPattern, wakes: Map<LocalDate, LocalTime>, on: LocalDate): List<Pair<LocalDate, LocalTime>> {
        val earliest = on.minusDays(LOOKBACK_DAYS)
        return generateSequence(on) { it.minusDays(1) }
            .takeWhile { it.isAfter(earliest) }
            .filter { d -> ramp.lastStepped == null || d.isAfter(ramp.lastStepped) }
            .filter { isHomeWeekday(it, pattern) }
            .mapNotNull { d -> wakes[d]?.let { d to it } }
            .take(SAMPLE)
            .toList()
    }

    fun evaluate(ramp: RampState, pattern: WeekPattern, wakes: Map<LocalDate, LocalTime>, on: LocalDate): Decision {
        val evaluated = ramp.copy(lastEvaluated = on)
        if (ramp.lastStepped == on) return Decision(evaluated, stepped = false)
        if (!ramp.homeTarget.isAfter(ramp.goal)) return Decision(evaluated, stepped = false)

        val sample = sampleOf(ramp, pattern, wakes, on)

        // No guessing: without five home mornings of data, the target holds.
        if (sample.size < SAMPLE) return Decision(evaluated, stepped = false)
        val good = sample.count { (d, t) -> isGoodMorning(d, t, pattern, ramp) }
        if (good < NEEDED) return Decision(evaluated, stepped = false)

        val stepped = ramp.homeTarget.minusMinutes(STEP_MINUTES).let { if (it.isBefore(ramp.goal)) ramp.goal else it }
        return Decision(evaluated.copy(homeTarget = stepped, lastStepped = on), stepped = true)
    }

    /**
     * The Sunday to evaluate for, if one is due: this Sunday from 20:00, or the most recent
     * Sunday if that one was missed (the phone was off, the worker didn't run).
     */
    fun dueEvaluation(ramp: RampState, now: LocalDateTime): LocalDate? {
        val today = now.toLocalDate()
        val sunday = if (today.dayOfWeek == DayOfWeek.SUNDAY) {
            if (now.toLocalTime().isBefore(EVALUATE_FROM)) today.minusWeeks(1) else today
        } else {
            today.with(TemporalAdjusters.previous(DayOfWeek.SUNDAY))
        }
        val last = ramp.lastEvaluated
        return if (last == null || last.isBefore(sunday)) sunday else null
    }

    /** "Set your watch to 7:30": shown for the week after the ramp moves, until it's ticked. */
    fun watchReminder(ramp: RampState, today: LocalDate): LocalTime? {
        val stepped = ramp.lastStepped ?: return null
        return if (today.isAfter(stepped) && !today.isAfter(stepped.plusDays(7))) ramp.homeTarget else null
    }

    fun watchRef(target: LocalTime): String = "watch:${Copy.time(target)}"
}
