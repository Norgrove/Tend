package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDate

/** Sennight can choose an anchor's days for one week; the week after goes back to its usual days. */
class WeekDaysTest {
    private val nextMonday = LocalDate.of(2026, 12, 7)
    private val gym = Fixtures.gym.copy(weekDays = mapOf(nextMonday to setOf(TUESDAY, FRIDAY)))

    private fun hasGym(d: LocalDate) = Schedule.on(d, listOf(gym), emptyList()).any { it.anchor.id == gym.id }

    @Test fun chosenDaysApplyToThatWeekOnly() {
        assertEquals(false, hasGym(nextMonday))
        assertEquals(true, hasGym(nextMonday.plusDays(1)))
        assertEquals(true, hasGym(nextMonday.plusDays(4)))
        assertEquals(true, hasGym(nextMonday.plusWeeks(1)))
        assertEquals(false, hasGym(nextMonday.plusWeeks(1).plusDays(1)))
    }
}
