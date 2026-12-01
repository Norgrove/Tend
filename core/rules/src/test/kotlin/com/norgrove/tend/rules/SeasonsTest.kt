package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SeasonsTest {
    private val sabbatical = SeasonSpec(1, "Sabbatical", SeasonKind.TIME_OFF, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 30))
    private val holiday = SeasonSpec(2, "Holiday", SeasonKind.AWAY, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 10))
    private val extension = SeasonSpec(3, "Extension build", SeasonKind.BUSY, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 31), confirmed = false)

    @Test fun timeOffMakesEveryDayAHomeDay() {
        val tuesday = LocalDate.of(2027, 4, 6)
        val pattern = Seasons.pattern(Fixtures.pattern, listOf(sabbatical))
        assertEquals(DayType.OFFICE, Fixtures.pattern.typeOf(tuesday))
        assertEquals(DayType.HOME, pattern.typeOf(tuesday))
        assertEquals(DayType.OFFICE, pattern.typeOf(LocalDate.of(2027, 3, 30)))
    }

    @Test fun timeOffHoldsTheWakeTime() {
        val ramp = RampState(homeTarget = LocalTime.of(7, 30))
        val sunday = LocalDate.of(2027, 4, 11)
        val wakes = (1L..20L).associate { sunday.minusDays(it) to LocalTime.of(7, 0) }
        assertEquals(LocalTime.of(7, 30), Seasons.evaluateRamp(ramp, Fixtures.pattern, wakes, sunday, listOf(sabbatical)).state.homeTarget)
    }

    @Test fun awayPausesAnchors() {
        val inAway = LocalDate.of(2027, 1, 7)
        val anchors = Seasons.anchors(Fixtures.anchors, listOf(holiday), inAway)
        assertTrue(Schedule.on(inAway, anchors, emptyList()).isEmpty())
        assertTrue(Schedule.on(LocalDate.of(2027, 1, 11), Seasons.anchors(Fixtures.anchors, listOf(holiday), LocalDate.of(2027, 1, 11)), emptyList()).isNotEmpty())
    }

    @Test fun busyAsksForTheSmallestVersionFirst() {
        assertTrue(Seasons.isBusy(LocalDate.of(2027, 2, 10), listOf(extension)))
        assertEquals(false, Seasons.isBusy(LocalDate.of(2027, 1, 10), listOf(extension)))
    }

    @Test fun sennightMentionsSeasonsStartingSoon() {
        assertEquals("Extension build starts in about 8 weeks, if it's still on.", Seasons.comingUp(LocalDate.of(2026, 12, 6), listOf(extension, sabbatical)))
        assertEquals("Sabbatical starts in 3 weeks.", Seasons.comingUp(LocalDate.of(2027, 3, 11), listOf(sabbatical)))
        assertNull(Seasons.comingUp(LocalDate.of(2026, 12, 6), listOf(sabbatical)))
    }

    @Test fun seasonDates() {
        assertEquals("April", Seasons.when_(sabbatical))
        assertEquals("February to March", Seasons.when_(extension))
        assertEquals("4 to 10 January", Seasons.when_(holiday))
    }
}
