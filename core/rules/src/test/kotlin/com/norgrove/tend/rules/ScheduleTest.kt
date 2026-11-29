package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.anchors
import com.norgrove.tend.rules.Fixtures.done
import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.read
import com.norgrove.tend.rules.Fixtures.thursday
import com.norgrove.tend.rules.Fixtures.undone
import com.norgrove.tend.rules.Fixtures.windDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {
    @Test fun thursdayHasGymWindDownAndReadInCueOrder() {
        val day = Schedule.on(thursday, anchors, emptyList())
        assertEquals(listOf("Gym", "Wind down", "Read"), day.map { it.anchor.name })
    }

    @Test fun pausedAnchorsStayAwayUntilTheirDate() {
        val wed = LocalDate.of(2026, 12, 2)
        assertTrue(Schedule.on(wed, anchors, emptyList()).none { it.anchor.name == "Touch rugby" })
        val janWed = LocalDate.of(2027, 1, 6)
        assertTrue(Schedule.on(janWed, anchors, emptyList()).any { it.anchor.name == "Touch rugby" })
    }

    @Test fun latestEventWins() {
        val events = listOf(done(gym, thursday, 12, 40), undone(gym, thursday, 12, 41))
        assertEquals(AnchorStatus.ToDo, Schedule.statusOf(gym, thursday, events))
        val again = events + done(gym, thursday, 12, 42, smallest = true)
        val s = Schedule.statusOf(gym, thursday, again)
        assertTrue(s is AnchorStatus.Done && s.smallest)
    }

    @Test fun sameInstantUsesInsertionOrder() {
        val events = listOf(done(gym, thursday, 12, 40, seq = 2), undone(gym, thursday, 12, 40, seq = 1))
        assertTrue(Schedule.statusOf(gym, thursday, events) is AnchorStatus.Done)
    }

    @Test fun swappingMovesTheAnchorToAnotherDay() {
        val saturday = LocalDate.of(2026, 12, 5)
        val swap = Event(gym.id, EventKind.SWAPPED, thursday.atTime(9, 0), thursday, swapTo = saturday)
        val thu = Schedule.on(thursday, anchors, listOf(swap))
        assertEquals(AnchorStatus.SwappedAway(saturday), thu.first { it.anchor == gym }.status)
        val sat = Schedule.on(saturday, anchors, listOf(swap))
        val moved = sat.first { it.anchor == gym }
        assertTrue(moved.swappedIn)
        assertEquals(AnchorStatus.ToDo, moved.status)
    }

    @Test fun undoingASwapBringsItBack() {
        val saturday = LocalDate.of(2026, 12, 5)
        val swap = Event(gym.id, EventKind.SWAPPED, thursday.atTime(9, 0), thursday, swapTo = saturday)
        val undo = undone(gym, thursday, 9, 5)
        assertEquals(AnchorStatus.ToDo, Schedule.on(thursday, anchors, listOf(swap, undo)).first { it.anchor == gym }.status)
        assertTrue(Schedule.on(saturday, anchors, listOf(swap, undo)).none { it.anchor == gym })
    }

    @Test fun tonightMovesItToTheEvening() {
        val swap = Event(gym.id, EventKind.SWAPPED, thursday.atTime(9, 0), thursday, swapTo = thursday)
        val day = Schedule.on(thursday, anchors, listOf(swap))
        val g = day.first { it.anchor == gym }
        assertTrue(g.tonight)
        assertEquals(AnchorStatus.ToDo, g.status)
        assertEquals(listOf(gym, windDown, read).map { it.name }, day.map { it.anchor.name })
    }

    @Test fun anchorsDontApplyBeforeTheyWereMade() {
        val newer = read.copy(createdOn = thursday)
        assertTrue(Schedule.on(thursday.minusDays(1), listOf(newer), emptyList()).isEmpty())
        assertEquals(1, Schedule.on(thursday, listOf(newer), emptyList()).size)
    }
}
