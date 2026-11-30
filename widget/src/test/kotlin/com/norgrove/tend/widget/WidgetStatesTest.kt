package com.norgrove.tend.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStatesTest {
    private val zone = WidgetFixtures.zone
    private val morning = WidgetFixtures.thursday.atTime(9, 0)

    @Test fun nextUpIsTheNextAnchorWithDone() {
        val s = WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, zone)
        assertEquals("Next up · 12:30", s.label)
        assertEquals("Gym", s.title)
        assertEquals("10 minutes counts", s.line)
        assertEquals(1L, s.anchorId)
        assertEquals("Next up · 12:30: Gym. 10 minutes counts", s.spoken)
    }

    @Test fun whenTodayIsDoneItShowsTomorrowWithoutAButton() {
        val s = WidgetStates.nextUp(WidgetFixtures.allDoneToday(), WidgetFixtures.thursday.atTime(23, 40), zone)
        assertEquals("Tomorrow · 12:30", s.label)
        assertEquals("Gym", s.title)
        assertNull(s.anchorId)
    }

    @Test fun theWeekFillsAndTodayHasItsArc() {
        val one = WidgetStates.week(WidgetFixtures.snapshot(listOf(WidgetFixtures.done(1, WidgetFixtures.thursday, 12))), morning, zone)
        assertEquals(listOf(true, true, false, false, false, false, false), one.days.map { it.filled })
        assertEquals(4, one.days[3].arcStep) // one of three done: a third of the way round
        assertTrue(one.spoken.startsWith("This week: Monday and Tuesday done"))
    }

    @Test fun depthIsNeverACount() {
        assertEquals(0, WidgetStates.depth(0))
        assertEquals(1, WidgetStates.depth(1))
        assertEquals(2, WidgetStates.depth(17))
    }
}
