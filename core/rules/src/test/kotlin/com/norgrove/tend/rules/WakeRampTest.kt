package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class WakeRampTest {
    private val eight = LocalTime.of(8, 0)
    private val sevenThirty = LocalTime.of(7, 30)

    // Sunday 13 December 2026. The home weekdays before it, newest first:
    // Fri 11, Thu 10, Mon 7, Fri 4, Thu 3 December and Mon 30 November.
    private val sunday = LocalDate.of(2026, 12, 13)
    private val homeDays = listOf(
        LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 7),
        LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 11, 30),
    )

    private fun wakes(vararg times: LocalTime?): Map<LocalDate, LocalTime> =
        homeDays.zip(times.toList()).mapNotNull { (d, t) -> t?.let { d to it } }.toMap()

    @Test fun goodWeekStepsOnce() {
        val ramp = RampState(homeTarget = eight)
        val w = wakes(LocalTime.of(7, 50), LocalTime.of(8, 10), LocalTime.of(7, 40), LocalTime.of(8, 5), LocalTime.of(8, 30))
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertTrue(d.stepped)
        assertEquals(sevenThirty, d.state.homeTarget)
        assertEquals(sunday, d.state.lastStepped)
        assertEquals(sunday, d.state.lastEvaluated)
    }

    @Test fun steppingTwiceTheSameNightDoesNothing() {
        val ramp = RampState(homeTarget = eight)
        val w = wakes(*Array(6) { LocalTime.of(7, 45) })
        val first = WakeRamp.evaluate(ramp, pattern, w, sunday)
        val again = WakeRamp.evaluate(first.state, pattern, w, sunday)
        assertFalse(again.stepped)
        assertEquals(sevenThirty, again.state.homeTarget)
    }

    @Test fun mixedWeekHolds() {
        val ramp = RampState(homeTarget = eight)
        // Three good out of five: not enough.
        val w = wakes(LocalTime.of(7, 50), LocalTime.of(9, 0), LocalTime.of(7, 40), LocalTime.of(8, 45), LocalTime.of(8, 0))
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertFalse(d.stepped)
        assertEquals(eight, d.state.homeTarget)
        assertNull(d.state.lastStepped)
        assertEquals(sunday, d.state.lastEvaluated)
    }

    @Test fun neverMovesLater() {
        val ramp = RampState(homeTarget = sevenThirty)
        val w = wakes(*Array(6) { LocalTime.of(9, 30) })
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertEquals(sevenThirty, d.state.homeTarget)
    }

    @Test fun neverPastSixThirty() {
        val ramp = RampState(homeTarget = Fixtures.sixThirty)
        val w = wakes(*Array(6) { LocalTime.of(6, 0) })
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertFalse(d.stepped)
        assertEquals(Fixtures.sixThirty, d.state.homeTarget)
    }

    @Test fun stepsToSixThirtyAndStops() {
        val ramp = RampState(homeTarget = LocalTime.of(7, 0))
        val w = wakes(*Array(6) { LocalTime.of(6, 40) })
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertTrue(d.stepped)
        assertEquals(Fixtures.sixThirty, d.state.homeTarget)
    }

    @Test fun missingDaysAreNotGuessed() {
        val ramp = RampState(homeTarget = eight)
        // Only four days of data: hold, rather than guess.
        val w = wakes(LocalTime.of(7, 50), null, LocalTime.of(7, 40), null, LocalTime.of(7, 30), LocalTime.of(7, 30))
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertFalse(d.stepped)
    }

    @Test fun officeAndWeekendWakesDontCount() {
        val ramp = RampState(homeTarget = eight)
        // Great office and weekend mornings, but no home-day data at all.
        val w = mapOf(
            LocalDate.of(2026, 12, 8) to LocalTime.of(6, 30),
            LocalDate.of(2026, 12, 9) to LocalTime.of(6, 30),
            LocalDate.of(2026, 12, 12) to LocalTime.of(7, 0),
            LocalDate.of(2026, 12, 13) to LocalTime.of(7, 0),
            LocalDate.of(2026, 12, 1) to LocalTime.of(6, 30),
            LocalDate.of(2026, 12, 2) to LocalTime.of(6, 30),
        )
        assertFalse(WakeRamp.evaluate(ramp, pattern, w, sunday).stepped)
    }

    @Test fun officeDaysAreFixed() {
        val ramp = RampState(homeTarget = eight)
        val tuesday = LocalDate.of(2026, 12, 8)
        assertEquals(Fixtures.sixThirty, WakeRamp.targetFor(tuesday, pattern, ramp))
        val stepped = WakeRamp.evaluate(ramp, pattern, wakes(*Array(6) { LocalTime.of(7, 45) }), sunday).state
        assertEquals(Fixtures.sixThirty, WakeRamp.targetFor(tuesday, pattern, stepped))
        assertEquals(sevenThirty, WakeRamp.targetFor(LocalDate.of(2026, 12, 14), pattern, stepped))
    }

    @Test fun onlyDaysSinceTheLastStepCount() {
        // Stepped to 7:30 on Sunday 6 December. The good 8:00 mornings before that don't count again.
        val ramp = RampState(homeTarget = sevenThirty, lastStepped = LocalDate.of(2026, 12, 6))
        val w = wakes(LocalTime.of(7, 40), LocalTime.of(7, 35), LocalTime.of(7, 30), LocalTime.of(7, 50), LocalTime.of(7, 55), LocalTime.of(7, 50))
        val d = WakeRamp.evaluate(ramp, pattern, w, sunday)
        assertFalse(d.stepped) // only three home weekdays since the last step
    }

    @Test fun goodMorningAllowsFifteenMinutesAndEarlier() {
        val ramp = RampState(homeTarget = eight)
        val thursday = Fixtures.thursday
        assertTrue(WakeRamp.isGoodMorning(thursday, LocalTime.of(8, 15), pattern, ramp))
        assertTrue(WakeRamp.isGoodMorning(thursday, LocalTime.of(6, 52), pattern, ramp))
        assertFalse(WakeRamp.isGoodMorning(thursday, LocalTime.of(8, 16), pattern, ramp))
    }

    @Test fun weekendsAllowAnHour() {
        val ramp = RampState(homeTarget = eight)
        val saturday = LocalDate.of(2026, 12, 5)
        assertTrue(WakeRamp.isGoodMorning(saturday, LocalTime.of(9, 0), pattern, ramp))
        assertFalse(WakeRamp.isGoodMorning(saturday, LocalTime.of(9, 1), pattern, ramp))
    }

    @Test fun watchReminderShowsTheWeekAfterAStepUntilTicked() {
        val ramp = RampState(homeTarget = sevenThirty, lastStepped = sunday)
        assertEquals(sevenThirty, WakeRamp.watchReminder(ramp, sunday.plusDays(1)))
        assertEquals(sevenThirty, WakeRamp.watchReminder(ramp, sunday.plusDays(7)))
        assertNull(WakeRamp.watchReminder(ramp, sunday))
        assertNull(WakeRamp.watchReminder(ramp, sunday.plusDays(8)))
        assertNull(WakeRamp.watchReminder(RampState(homeTarget = eight), sunday.plusDays(1)))
    }

    @Test fun dueOnSundayNightOrTheNextOpen() {
        val ramp = RampState(homeTarget = eight, lastEvaluated = LocalDate.of(2026, 12, 6))
        // Sunday 13 December after 20:00: due.
        assertEquals(sunday, WakeRamp.dueEvaluation(ramp, sunday.atTime(21, 0)))
        // Sunday before the evening: not yet.
        assertNull(WakeRamp.dueEvaluation(ramp, sunday.atTime(9, 0)))
        // Missed it: Monday morning catches up for last Sunday.
        assertEquals(sunday, WakeRamp.dueEvaluation(ramp, sunday.plusDays(1).atTime(7, 0)))
        // Already done.
        assertNull(WakeRamp.dueEvaluation(ramp.copy(lastEvaluated = sunday), sunday.plusDays(1).atTime(7, 0)))
    }
}
