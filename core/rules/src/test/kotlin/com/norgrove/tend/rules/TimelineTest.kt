package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TimelineTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val sabbatical = SeasonSpec(1, "Sabbatical", SeasonKind.TIME_OFF, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 30))
    private val extension = SeasonSpec(2, "Extension build", SeasonKind.BUSY, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 31))

    @Test fun monthsRunFromNowToTheLastThing() {
        val t = Timeline.build(today, listOf(extension, sabbatical), until = null)
        assertEquals(listOf("Dec", "Jan", "Feb", "Mar", "Apr"), t.months)
        val ext = t.lanes.single { it.label == "Extension build" }
        // February 1 to March 31 of a December-to-April axis: from 2/5 to 4/5.
        assertEquals(0.4f, ext.bars.single().start, 0.02f)
        assertEquals(0.8f, ext.bars.single().end, 0.02f)
    }

    @Test fun atLeastFourMonthsAndNoMoreThanTwelve() {
        assertEquals(4, Timeline.build(today, emptyList(), until = today.plusDays(10)).months.size)
        assertEquals(12, Timeline.build(today, emptyList(), until = today.plusYears(3)).months.size)
    }
}
