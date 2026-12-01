package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.read
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalTime

class SennightTest {
    private val monday = LocalDate.of(2026, 11, 30)
    private val sunday = LocalDate.of(2026, 12, 6)
    private fun day(n: Long) = monday.plusDays(n)
    private val pattern = WeekPattern(Fixtures.pattern.days.mapValues { (d, s) -> if (d == TUESDAY || d == WEDNESDAY) s.copy(commute = "Cycle") else s })
    private val ramp = RampState(homeTarget = LocalTime.of(8, 0))

    @Test fun weekDates() {
        assertEquals(monday, Sennight.weekStart(Fixtures.thursday))
        assertEquals(sunday, Sennight.dayOf(Fixtures.thursday))
        assertEquals(LocalDate.of(2026, 12, 7), Sennight.nextWeekStart(sunday))
        assertEquals("30 November to 6 December", Sennight.weekRange(Fixtures.thursday))
        assertEquals("Sunday 6 December", Sennight.dateLine(sunday))
    }

    @Test fun packsForNextWeeksOfficeDays() {
        val p = Sennight.packing(LocalDate.of(2026, 12, 7), pattern)!!
        assertEquals("Pack for Tuesday and Wednesday", p.title)
        assertEquals(listOf("Cycling kit", "Office clothes for Tuesday", "Office clothes for Wednesday", "Laptop and charger"), p.items)
    }

    @Test fun noOfficeDaysNoPacking() {
        val home = WeekPattern(Fixtures.pattern.days.mapValues { (_, s) -> if (s.type == DayType.OFFICE) s.copy(type = DayType.HOME, fixedWake = null) else s })
        assertEquals(null, Sennight.packing(LocalDate.of(2026, 12, 7), home))
    }

    /** The week in the renders: up on time most weekdays, gym twice and a comeback, reading most nights. */
    private fun renderWeek(): Pair<List<Event>, Map<LocalDate, LocalTime>> {
        val wakes = mapOf(
            day(0) to LocalTime.of(7, 50), day(1) to LocalTime.of(6, 35), day(2) to LocalTime.of(7, 10),
            day(3) to LocalTime.of(7, 40), day(4) to LocalTime.of(7, 55),
        )
        val events = listOf(
            Fixtures.done(gym, day(0)), Fixtures.done(read, day(0), 23),
            // Tuesday and Wednesday: nothing, so Thursday is a comeback.
            Fixtures.done(gym, day(3)), Fixtures.done(read, day(3), 23),
            Fixtures.done(read, day(4), 23), Fixtures.done(read, day(5), 23), Fixtures.done(read, day(6), 23),
        )
        return events to wakes
    }

    @Test fun summaryLinesForTheRenderWeek() {
        val (events, wakes) = renderWeek()
        val lines = Sennight.summary(sunday, pattern, ramp, Fixtures.anchors, events, wakes, startedOn = monday)
        assertEquals(listOf("4 of 5 weekdays up on time", "Gym 2 of 3, plus a comeback on Thursday", "Read most nights"), lines)
    }

    @Test fun summaryNeverShowsAZero() {
        val lines = Sennight.summary(sunday, pattern, ramp, Fixtures.anchors, emptyList(), emptyMap(), startedOn = monday)
        assertTrue(lines.isEmpty())
    }

    @Test fun someNightsWhenItsAFew() {
        val events = listOf(Fixtures.done(read, day(1), 23), Fixtures.done(read, day(2), 23))
        val lines = Sennight.summary(sunday, pattern, ramp, listOf(read), events, emptyMap(), startedOn = monday)
        assertEquals(listOf("Read some nights"), lines)
    }

    @Test fun wakeExplanationWhenItSteps() {
        val (_, wakes) = renderWeek()
        val all = wakes + mapOf(LocalDate.of(2026, 11, 26) to LocalTime.of(7, 45), LocalDate.of(2026, 11, 27) to LocalTime.of(8, 10))
        val w = Sennight.wake(ramp, pattern, all, sunday)
        assertEquals(LocalTime.of(7, 30), w.proposed)
        assertEquals("You were up by 8:00 on five mornings, so this moves half an hour earlier. Set it on your watch tonight.", w.reason)
    }

    @Test fun wakeHoldsWithFewGoodMornings() {
        val wakes = (0L..4L).filter { it != 1L && it != 2L }.associate { day(it) to LocalTime.of(9, 0) } +
            mapOf(LocalDate.of(2026, 11, 26) to LocalTime.of(7, 45), LocalDate.of(2026, 11, 27) to LocalTime.of(8, 0))
        val w = Sennight.wake(ramp, pattern, wakes, sunday)
        assertEquals(LocalTime.of(8, 0), w.proposed)
        assertEquals("You were up by 8:00 on two mornings, so this stays at 8:00 for another week.", w.reason)
    }

    @Test fun wakeHoldsWithoutEnoughMornings() {
        val w = Sennight.wake(ramp, pattern, emptyMap(), sunday)
        assertEquals("Not enough mornings to go on yet, so this stays at 8:00.", w.reason)
    }

    @Test fun wakeAtTheGoal() {
        val w = Sennight.wake(ramp.copy(homeTarget = LocalTime.of(6, 30)), pattern, emptyMap(), sunday)
        assertEquals("6:30 was the goal, and you're there.", w.reason)
    }

    @Test fun anchorsWithChosenDays() {
        assertEquals(listOf(gym, Fixtures.pack), Sennight.planned(Fixtures.anchors, LocalDate.of(2026, 12, 7)))
    }

    @Test fun weekSortedLine() {
        val c = Sennight.Choices(
            packedAll = true,
            booked = listOf("Haircut"),
            upkeepDone = listOf("Manscaping"),
            givenADay = 2,
            days = listOf("Gym" to setOf(MONDAY, THURSDAY, FRIDAY)),
            wake = LocalTime.of(7, 30),
        )
        assertEquals("Bags packed, haircut on the list, manscaping done, two things given a day. Gym Monday, Thursday and Friday. Up at 7:30.", Sennight.sorted(c))
    }

    @Test fun weekSortedWithLittleChosen() {
        assertEquals("Up at 8:00.", Sennight.sorted(Sennight.Choices(wake = LocalTime.of(8, 0))))
    }
}
