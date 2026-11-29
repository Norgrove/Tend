package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.anchors
import com.norgrove.tend.rules.Fixtures.done
import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.thursday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NudgesTest {
    private fun plan(events: List<Event>, h: Int) =
        Nudges.plan(Schedule.on(thursday, anchors, events), thursday.atTime(h, 0))

    @Test fun oneNudgePerTimedAnchorAtItsCue() {
        val p = plan(emptyList(), 8)
        assertEquals(listOf(gym.id), p.map { it.anchorId })
        assertEquals(thursday.atTime(12, 30), p.single().at)
        assertEquals("Gym after lunch. Ten minutes still counts.", p.single().text)
    }

    @Test fun doneAnchorsAreNotNudged() {
        assertTrue(plan(listOf(done(gym, thursday, 12, 0)), 8).isEmpty())
    }

    @Test fun pastCuesAreNotNudged() {
        assertTrue(plan(emptyList(), 13).isEmpty())
    }

    @Test fun quietHoursAreRespected() {
        assertTrue(Nudges.isQuiet(LocalTime.of(22, 30)))
        assertTrue(Nudges.isQuiet(LocalTime.of(3, 0)))
        assertTrue(Nudges.isQuiet(LocalTime.of(6, 59)))
        assertFalse(Nudges.isQuiet(LocalTime.of(7, 0)))
        assertFalse(Nudges.isQuiet(LocalTime.of(22, 29)))
        // Wind down at 22:30 falls inside quiet hours, so it never buzzes.
        assertTrue(plan(emptyList(), 8).none { it.anchorId == Fixtures.windDown.id })
    }
}
