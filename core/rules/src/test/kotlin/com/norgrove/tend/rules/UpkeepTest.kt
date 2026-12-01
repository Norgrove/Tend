package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UpkeepTest {
    private val sunday = LocalDate.of(2026, 12, 6)
    private val haircut = UpkeepSpec(1, "Haircut", everyDays = 42, lastDone = LocalDate.of(2026, 10, 26), needsBooking = true)
    private val manscaping = UpkeepSpec(2, "Manscaping", everyDays = 14, lastDone = LocalDate.of(2026, 11, 22))

    private fun done(u: UpkeepSpec, date: LocalDate, h: Int = 10, seq: Long = 0) =
        Event(null, EventKind.DONE, date.atTime(h, 0), date, ref = Upkeep.ref(u.id), seq = seq)

    private fun undone(u: UpkeepSpec, date: LocalDate, h: Int = 10, seq: Long = 1) =
        Event(null, EventKind.UNDONE, date.atTime(h, 1), date, ref = Upkeep.ref(u.id), seq = seq)

    @Test fun dueIsLastDonePlusInterval() {
        assertEquals(LocalDate.of(2026, 12, 7), Upkeep.dueOn(haircut, emptyList()))
        assertEquals(sunday, Upkeep.dueOn(manscaping, emptyList()))
    }

    @Test fun neverDoneIsDueFromTheDayItWasAdded() {
        val fresh = UpkeepSpec(3, "Plants", everyDays = 7, lastDone = null, createdOn = LocalDate.of(2026, 12, 1))
        assertEquals(LocalDate.of(2026, 12, 1), Upkeep.dueOn(fresh, emptyList()))
    }

    @Test fun tickingResetsTheClockAndUntickingPutsItBack() {
        assertEquals(LocalDate.of(2026, 12, 20), Upkeep.dueOn(manscaping, listOf(done(manscaping, sunday))))
        assertEquals(sunday, Upkeep.dueOn(manscaping, listOf(done(manscaping, sunday), undone(manscaping, sunday))))
    }

    @Test fun anOlderTickNeverMovesTheClockBack() {
        assertEquals(LocalDate.of(2026, 12, 7), Upkeep.dueOn(haircut, listOf(done(haircut, LocalDate.of(2026, 9, 1)))))
    }

    @Test fun labelsAreNeverOverdue() {
        assertEquals("Today", Upkeep.dueLabel(manscaping, emptyList(), sunday))
        assertEquals("Due next week", Upkeep.dueLabel(haircut, emptyList(), sunday))
        assertEquals("Due now", Upkeep.dueLabel(manscaping, emptyList(), sunday.plusDays(3)))
        assertEquals("Due Friday", Upkeep.dueLabel(haircut.copy(lastDone = LocalDate.of(2026, 10, 30)), emptyList(), LocalDate.of(2026, 12, 7)))
        assertEquals("Due 1 January", Upkeep.dueLabel(haircut.copy(lastDone = LocalDate.of(2026, 11, 20)), emptyList(), sunday))
    }

    @Test fun tomorrowWithinTheSameWeekSaysTomorrow() {
        assertEquals("Due tomorrow", Upkeep.dueLabel(manscaping, emptyList(), LocalDate.of(2026, 12, 5)))
    }

    @Test fun showsUpAWeekBeforeItsDue() {
        assertTrue(Upkeep.inWindow(haircut, emptyList(), sunday))
        assertFalse(Upkeep.inWindow(haircut, emptyList(), LocalDate.of(2026, 11, 29)))
        assertTrue(Upkeep.inWindow(haircut, emptyList(), LocalDate.of(2026, 11, 30)))
    }

    @Test fun lastOneAndIntervalWording() {
        assertEquals("Due next week · last one 26 October", Upkeep.detail(haircut, emptyList(), sunday))
        assertEquals("Every 6 weeks", Upkeep.interval(42))
        assertEquals("Every 2 weeks", Upkeep.interval(14))
        assertEquals("Every week", Upkeep.interval(7))
        assertEquals("Every 10 days", Upkeep.interval(10))
        assertEquals("Every day", Upkeep.interval(1))
    }

    @Test fun neverDoneHasNoLastOne() {
        val fresh = UpkeepSpec(3, "Plants", everyDays = 7, lastDone = null, createdOn = sunday)
        assertEquals("Today", Upkeep.detail(fresh, emptyList(), sunday))
        assertNull(Upkeep.lastDone(fresh, emptyList()))
    }
}
