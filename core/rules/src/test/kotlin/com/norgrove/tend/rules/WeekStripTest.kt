package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.anchors
import com.norgrove.tend.rules.Fixtures.done
import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.pack
import com.norgrove.tend.rules.Fixtures.read
import com.norgrove.tend.rules.Fixtures.thursday
import com.norgrove.tend.rules.Fixtures.windDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeekStripTest {
    private val monday = LocalDate.of(2026, 11, 30)
    private val started = LocalDate.of(2026, 11, 1)

    @Test fun aDayFillsWhenEverythingScheduledIsDone() {
        val events = listOf(gym, read, windDown, pack).map { done(it, monday, 12, smallest = it == gym) }
        val week = WeekStrip.week(thursday, anchors, events, started, comeback = false)
        assertEquals(7, week.size)
        assertEquals(monday, week.first().date)
        assertTrue(week[0].filled)
        assertFalse(week[1].filled)
        assertTrue(week[3].isToday)
    }

    @Test fun restAndSwapsDontCountAgainst() {
        val events = listOf(read, windDown, pack).map { done(it, monday, 20) } +
            Event(gym.id, EventKind.REST_DAY, monday.atTime(9, 0), monday)
        assertTrue(WeekStrip.week(thursday, anchors, events, started, false)[0].filled)
    }

    @Test fun futureAndEmptyDaysStayEmpty() {
        val week = WeekStrip.week(thursday, anchors, emptyList(), started, false)
        assertTrue(week.none { it.filled || it.heart })
    }

    @Test fun comebackPutsTheHeartOnToday() {
        val week = WeekStrip.week(thursday, anchors, emptyList(), started, comeback = true)
        assertTrue(week[3].heart)
        assertFalse(week[3].filled)
    }
}
