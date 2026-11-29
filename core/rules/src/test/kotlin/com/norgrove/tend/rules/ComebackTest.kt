package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.anchors
import com.norgrove.tend.rules.Fixtures.done
import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.read
import com.norgrove.tend.rules.Fixtures.thursday
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ComebackTest {
    private val started = LocalDate.of(2026, 11, 23)
    private val monday = LocalDate.of(2026, 11, 30)
    private val tuesday = monday.plusDays(1)

    private fun comeback(events: List<Event>, today: LocalDate = thursday, startedOn: LocalDate = started) =
        Comeback.isComebackDay(today, anchors, events, startedOn)

    @Test fun twoEmptyDaysThenDoneIsAComeback() {
        // Done on Monday and Tuesday, nothing Wednesday... only one empty day before Thursday.
        val events = listOf(done(read, monday, 23), done(read, tuesday, 23), done(gym, thursday, 12, 40))
        assertFalse(comeback(events))
        // Nothing Tuesday or Wednesday: two empty scheduled days.
        val gap = listOf(done(read, monday, 23), done(gym, thursday, 12, 40))
        assertTrue(comeback(gap))
    }

    @Test fun noDoneTodayMeansNoCardYet() {
        val events = listOf(done(read, monday, 23))
        assertFalse(comeback(events))
    }

    @Test fun itClearsTheNextDay() {
        val gap = listOf(done(read, monday, 23), done(gym, thursday, 12, 40))
        assertFalse(comeback(gap + done(gym, thursday.plusDays(1), 12), today = thursday.plusDays(1)))
    }

    @Test fun restDaysAreNotEmptyDays() {
        val rest = listOf(read, Fixtures.windDown, Fixtures.pack).map {
            Event(it.id, EventKind.REST_DAY, tuesday.atTime(9, 0), tuesday)
        }
        // Monday done, Tuesday all rest, Wednesday empty: only one empty day.
        val events = listOf(done(read, monday, 23), done(gym, thursday, 12, 40)) + rest
        assertFalse(comeback(events))
    }

    @Test fun daysBeforeSetupDontCount() {
        // Set up on Wednesday: Thursday's first Done isn't a comeback.
        assertFalse(comeback(listOf(done(gym, thursday, 12, 40)), startedOn = thursday.minusDays(1)))
    }

    @Test fun undoneDoesntCount() {
        val gap = listOf(done(read, monday, 23), done(gym, thursday, 12, 40), Fixtures.undone(gym, thursday, 12, 41))
        assertFalse(comeback(gap))
    }
}
