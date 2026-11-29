package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.anchors
import com.norgrove.tend.rules.Fixtures.done
import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.read
import com.norgrove.tend.rules.Fixtures.thursday
import com.norgrove.tend.rules.Fixtures.windDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NextUpTest {
    private fun next(events: List<Event>, h: Int, m: Int = 0) =
        NextUp.pick(Schedule.on(thursday, anchors, events), thursday.atTime(h, m))

    @Test fun morningShowsGymWithItsTime() {
        val n = next(emptyList(), 9) as NextUp.Anchor
        assertEquals(gym, n.item.anchor)
        assertEquals("Next up · 12:30", n.label)
    }

    @Test fun afterItsTimeTheLabelDropsTheClock() {
        val n = next(emptyList(), 13) as NextUp.Anchor
        assertEquals(gym, n.item.anchor)
        assertEquals("Next up", n.label)
    }

    @Test fun doneMovesTheNextOneUp() {
        val n = next(listOf(done(gym, thursday, 12, 40)), 13) as NextUp.Anchor
        assertEquals(windDown, n.item.anchor)
        assertEquals("Next up · 22:30", n.label)
    }

    @Test fun bedtimeAnchorsSayTonight() {
        val n = next(listOf(done(gym, thursday, 12, 40), done(windDown, thursday, 22, 31)), 22, 35) as NextUp.Anchor
        assertEquals(read, n.item.anchor)
        assertEquals("Next up · tonight", n.label)
    }

    @Test fun restedAndSwappedAreSkipped() {
        val rest = Event(gym.id, EventKind.REST_DAY, thursday.atTime(9, 0), thursday)
        val n = next(listOf(rest), 9) as NextUp.Anchor
        assertEquals(windDown, n.item.anchor)
    }

    @Test fun allDoneIsQuiet() {
        val all = listOf(done(gym, thursday), done(windDown, thursday, 22, 31), done(read, thursday, 23))
        assertEquals(NextUp.AllDone, next(all, 23, 5))
    }

    @Test fun nothingScheduledIsEmpty() {
        assertTrue(NextUp.pick(emptyList(), thursday.atTime(9, 0)) is NextUp.Empty)
    }
}
