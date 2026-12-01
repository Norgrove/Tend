package com.norgrove.tend.rules

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Sennight: the weekly look back and plan ahead, on Sunday. Plain rules for what it says;
 * every step only shows when it has something in it.
 */
object Sennight {
    /** The Sunday notification. */
    val NUDGE_AT: LocalTime = LocalTime.of(17, 0)

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The Sunday this week's Sennight belongs to. */
    fun dayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

    fun nextWeekStart(date: LocalDate): LocalDate = weekStart(date).plusWeeks(1)

    /** "30 November to 6 December". */
    fun weekRange(date: LocalDate): String = "${Copy.dayMonth(weekStart(date))} to ${Copy.dayMonth(dayOf(date))}"

    /** "Sunday 6 December". */
    fun dateLine(date: LocalDate): String = "${Copy.weekday(date.dayOfWeek)} ${Copy.dayMonth(date)}"

    // -- Your Sennight: a few kind facts about the week --------------------------------------

    /**
     * Up to three lines about the week so far: wake times, then anchors in their order.
     * Only what went well is counted; nothing ever reads as a zero.
     */
    fun summary(
        today: LocalDate,
        pattern: WeekPattern,
        ramp: RampState,
        anchors: List<AnchorSpec>,
        events: List<Event>,
        wakes: Map<LocalDate, LocalTime>,
        startedOn: LocalDate,
    ): List<String> {
        val start = maxOf(weekStart(today), startedOn)
        val days = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
        val lines = mutableListOf<String>()

        val weekdays = days.filter { it.dayOfWeek <= DayOfWeek.FRIDAY && wakes[it] != null }
        val good = weekdays.count { WakeRamp.isGoodMorning(it, wakes.getValue(it), pattern, ramp) }
        if (good > 0) lines += "$good of ${weekdays.size} weekdays up on time"

        val comeback = days.lastOrNull { Comeback.isComebackDay(it, anchors, events, startedOn) }
        var comebackSaid = false
        for (a in anchors.sortedBy { it.sortOrder }) {
            val scheduled = days.flatMap { d -> Schedule.on(d, listOf(a), events).filter { it.status.countsTowardDay } }
            if (scheduled.isEmpty()) continue
            val done = scheduled.count { it.isDone }
            if (done == 0) continue
            val line = if (a.days.size == 7) {
                val nights = if (a.cueTime == null || a.cueTime >= LocalTime.of(18, 0)) "nights" else "days"
                "${a.name} ${if (done * 2 > scheduled.size) "most" else "some"} $nights"
            } else {
                val plus = if (comeback != null && !comebackSaid) ", plus a comeback on ${Copy.weekday(comeback.dayOfWeek)}" else ""
                if (plus.isNotEmpty()) comebackSaid = true
                "${a.name} $done of ${scheduled.size}$plus"
            }
            lines += line
        }
        if (comeback != null && !comebackSaid) lines += "A comeback on ${Copy.weekday(comeback.dayOfWeek)}"
        return lines.take(3)
    }

    // -- Pack for the office days --------------------------------------------------------

    data class Packing(val title: String, val items: List<String>)

    /** What to pack for next week's office days, or null when there are none. */
    fun packing(nextMonday: LocalDate, pattern: WeekPattern): Packing? {
        val office = (0L..6L).map { nextMonday.plusDays(it) }.filter { pattern.typeOf(it) == DayType.OFFICE }
        if (office.isEmpty()) return null
        val names = office.map { Copy.weekday(it.dayOfWeek) }
        val items = buildList {
            if (office.any { pattern.spec(it).commute.equals("Cycle", ignoreCase = true) }) add("Cycling kit")
            names.forEach { add("Office clothes for $it") }
            add("Laptop and charger")
        }
        return Packing("Pack for ${Copy.list(names)}", items)
    }

    // -- Next week -------------------------------------------------------------------------

    /** Anchors that run on chosen days rather than every day, so their days are worth choosing. */
    fun planned(anchors: List<AnchorSpec>, nextMonday: LocalDate): List<AnchorSpec> =
        anchors.filter { it.days.size in 1..6 && it.isActiveOn(nextMonday.plusDays(6)) }.sortedBy { it.sortOrder }

    data class Wake(val proposed: LocalTime, val reason: String)

    /** The home-day wake time for next week, from the ramp, and why. */
    fun wake(ramp: RampState, pattern: WeekPattern, wakes: Map<LocalDate, LocalTime>, sunday: LocalDate): Wake {
        val now = Copy.time(ramp.homeTarget)
        if (!ramp.homeTarget.isAfter(ramp.goal)) return Wake(ramp.homeTarget, "${Copy.time(ramp.goal)} was the goal, and you're there.")
        val decision = WakeRamp.evaluate(ramp, pattern, wakes, sunday)
        val sample = WakeRamp.sample(ramp, pattern, wakes, sunday)
        val by = "You were up by $now on ${Copy.count(sample.good)} mornings"
        return when {
            decision.stepped -> {
                val step = ChronoUnit.MINUTES.between(decision.state.homeTarget, ramp.homeTarget)
                val amount = if (step == 30L) "half an hour" else "$step minutes"
                Wake(decision.state.homeTarget, "$by, so this moves $amount earlier. Set it on your watch tonight.")
            }
            sample.mornings < WakeRamp.SAMPLE -> Wake(ramp.homeTarget, "Not enough mornings to go on yet, so this stays at $now.")
            else -> Wake(ramp.homeTarget, "$by, so this stays at $now for another week.")
        }
    }

    // -- Week sorted --------------------------------------------------------------------------

    data class Choices(
        val packedAll: Boolean = false,
        val booked: List<String> = emptyList(),
        val upkeepDone: List<String> = emptyList(),
        val givenADay: Int = 0,
        /** Projects whose next step was given a day. */
        val steps: List<String> = emptyList(),
        val days: List<Pair<String, Set<DayOfWeek>>> = emptyList(),
        val wake: LocalTime,
    )

    /** "Bags packed, haircut on the list. Gym Monday, Thursday and Friday. Up at 7:30." */
    fun sorted(c: Choices): String {
        val done = buildList {
            if (c.packedAll) add("Bags packed")
            c.booked.forEach { add("${it.replaceFirstChar(Char::lowercase)} on the list") }
            c.upkeepDone.forEach { add("${it.replaceFirstChar(Char::lowercase)} done") }
            if (c.givenADay > 0) add("${Copy.count(c.givenADay)} thing${if (c.givenADay == 1) "" else "s"} given a day")
            c.steps.forEach { add("a small step for $it") }
        }
        val parts = buildList {
            if (done.isNotEmpty()) add(done.joinToString(", ").replaceFirstChar(Char::uppercase) + ".")
            c.days.filter { it.second.isNotEmpty() }.forEach { (name, days) -> add("$name ${Copy.days(days)}.") }
            add("Up at ${Copy.time(c.wake)}.")
        }
        return parts.joinToString(" ")
    }
}
