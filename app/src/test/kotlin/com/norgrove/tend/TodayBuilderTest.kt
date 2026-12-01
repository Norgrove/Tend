package com.norgrove.tend

import com.norgrove.tend.data.Seed
import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Via
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.today.HeroUi
import com.norgrove.tend.today.Resting
import com.norgrove.tend.today.RowUi
import com.norgrove.tend.today.TodayBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TodayBuilderTest {
    private val zone = TodayFixtures.zone

    private fun build(state: Pair<com.norgrove.tend.data.TendSnapshot, java.time.LocalDateTime>, optimistic: Map<Long, Boolean> = emptyMap(), chosen: Set<Long> = emptySet()) =
        TodayBuilder.build(state.first, state.second, zone, chosen, optimistic)

    @Test fun morningMatchesTheRender() {
        val ui = build(TodayFixtures.morning)
        assertEquals("Thursday 3 December", ui.dateLine)
        assertEquals("Good morning", ui.greeting.full)
        val hero = ui.hero as HeroUi.Anchor
        assertEquals("Gym", hero.title)
        assertEquals("Next up · 12:30", hero.label)
        assertEquals("After lunch. Ten minutes still counts.", hero.line)
        assertEquals("10 min version", hero.secondary)
        // The hero isn't repeated as a row.
        assertEquals(listOf("wake", "anchor-3", "anchor-2"), ui.rows.map { it.key })
        assertTrue((ui.rows.first() as RowUi.Wake).detail.startsWith("6:52 · "))
        assertEquals(listOf(true, true, false, false, false, false, false), ui.week.map { it.filled })
        assertTrue(ui.week[3].isToday)
    }

    @Test fun heroDoneMovesTheNextOneUpAndTheRowStaysInPlace() {
        val ui = build(TodayFixtures.morning, optimistic = mapOf(1L to true))
        assertEquals("Wind down", (ui.hero as HeroUi.Anchor).title)
        assertEquals(listOf("wake", "anchor-1", "anchor-2"), ui.rows.map { it.key })
        assertTrue((ui.rows[1] as RowUi.Anchor).done)
    }

    @Test fun smallestChosenCrossFadesTheLine() {
        val ui = build(TodayFixtures.morning, chosen = setOf(1L))
        assertEquals("Ten minutes. Still counts.", (ui.hero as HeroUi.Anchor).line)
    }

    @Test fun eveningShowsTheGymDoneTime() {
        val ui = build(TodayFixtures.evening)
        assertEquals("Good evening", ui.greeting.full)
        assertEquals("Wind down", (ui.hero as HeroUi.Anchor).title)
        val gym = ui.rows.first { it.key == "anchor-1" } as RowUi.Anchor
        assertTrue(gym.done)
        assertEquals("12:40", gym.detail)
    }

    @Test fun comebackPutsTheHeartOnToday() {
        val ui = build(TodayFixtures.comeback)
        assertTrue(ui.comeback)
        assertTrue(ui.week[3].heart)
        val gym = ui.rows.first { it.key == "anchor-1" } as RowUi.Anchor
        assertEquals("12:40 · 10 min", gym.detail)
    }

    @Test fun theComebackIsGoneTheNextDay() {
        val (snap, now) = TodayFixtures.comeback
        val friday = TodayBuilder.build(snap, now.plusDays(1).withHour(9), zone)
        assertFalse(friday.comeback)
    }

    @Test fun allDoneIsQuiet() {
        val ui = build(TodayFixtures.allDoneToday)
        assertEquals(HeroUi.AllDone, ui.hero)
        assertTrue(ui.dayFilled)
        assertTrue(ui.week[3].filled)
    }

    @Test fun restDayAndSwapShowAsResting() {
        val (snap, now) = TodayFixtures.morning
        val today = now.toLocalDate()
        val extra = listOf(
            Activity(900, 3, ActivityKind.REST_DAY, now.atZone(zone).toInstant(), Via.APP, false, today),
            Activity(901, 2, ActivityKind.SWAPPED, now.atZone(zone).toInstant(), Via.APP, false, today, swapTo = today.plusDays(2)),
        )
        val ui = TodayBuilder.build(snap.copy(activities = snap.activities + extra), now, zone)
        val wind = ui.rows.first { it.key == "anchor-3" } as RowUi.Anchor
        val read = ui.rows.first { it.key == "anchor-2" } as RowUi.Anchor
        assertEquals(Resting.REST_DAY, wind.resting)
        assertEquals(Resting.MOVED, read.resting)
        assertEquals("Moved to Saturday", read.detail)
    }

    @Test fun swapOptionsForGymOnThursday() {
        val (snap, now) = TodayFixtures.morning
        val sheet = TodayBuilder.sheet(snap, 1, now, zone)!!
        assertEquals(listOf("Tonight", "Saturday", "Sunday"), sheet.swapOptions.map { it.label })
        assertEquals("12:30 · after lunch", sheet.subtitle)
        assertEquals("Do the ten-minute version", sheet.smallestTitle)
    }

    @Test fun watchRowAfterTheRampMoves() {
        val (snap, now) = TodayFixtures.morning
        val stepped = snap.copy(ramp = snap.ramp.copy(homeTarget = java.time.LocalTime.of(7, 30), lastStepped = LocalDate.of(2026, 11, 29)))
        val ui = TodayBuilder.build(stepped, now, zone)
        val watch = ui.rows.first { it is RowUi.Watch } as RowUi.Watch
        assertEquals(Copy.watchLine(java.time.LocalTime.of(7, 30)), watch.title)
        assertFalse(watch.done)
    }

    @Test fun pausedRugbyNeverShows() {
        val (snap, now) = TodayFixtures.morning
        val wednesday = TodayBuilder.build(snap, now.minusDays(1), zone)
        assertTrue(wednesday.rows.none { it is RowUi.Anchor && it.title == "Touch rugby" })
        assertTrue(Seed.anchors(LocalDate.now()).any { it.name == "Touch rugby" })
    }

    @Test fun looseEndsAndDueUpkeepShowOnTheirDay() {
        val (snap, now) = TodayFixtures.morning
        val sunday = LocalDate.of(2026, 12, 6)
        val end = com.norgrove.tend.data.db.LooseEndItem(9, "Check when touch rugby restarts", sunday, created = java.time.Instant.EPOCH)
        // Upkeep done by hand (not booked ahead), due on Sunday.
        val byHand = TodayFixtures.upkeep.single().copy(id = 2, needsBooking = false, everyDays = 14, lastDone = LocalDate.of(2026, 11, 22))
        val withPlans = snap.copy(upkeep = TodayFixtures.upkeep + byHand, looseEnds = listOf(end))
        // Thursday: neither is due yet.
        assertTrue(TodayBuilder.build(withPlans, now, TodayFixtures.zone).rows.none { it is RowUi.Thing })
        // Sunday: the loose end, and the by-hand upkeep (due today). Booked-ahead upkeep waits for Sennight.
        val things = TodayBuilder.build(withPlans, sunday.atTime(9, 0), TodayFixtures.zone).rows.filterIsInstance<RowUi.Thing>()
        assertEquals(listOf("Check when touch rugby restarts", "Haircut"), things.map { it.title })
        assertEquals(listOf("Planned in Sennight", "Every 2 weeks"), things.map { it.detail })
        // Ticked today, it stays for the day, done.
        val ticked = withPlans.copy(activities = withPlans.activities + Activity(999, null, ActivityKind.DONE, sunday.atTime(10, 0).atZone(TodayFixtures.zone).toInstant(), Via.APP, false, sunday, ref = "upkeep:2"))
        val after = TodayBuilder.build(ticked, sunday.atTime(11, 0), TodayFixtures.zone).rows.filterIsInstance<RowUi.Thing>()
        assertTrue(after.single { it.title == "Haircut" }.done)
    }

    @Test fun aStepGivenTodayShowsWithItsProject() {
        val (snap, now) = TodayFixtures.projects
        val planned = snap.copy(steps = listOf(TodayFixtures.step(1, 0, "Check you have a provisional licence", planned = now.toLocalDate())))
        val row = TodayBuilder.build(planned, now, TodayFixtures.zone).rows.filterIsInstance<RowUi.Thing>().single()
        assertEquals("Check you have a provisional licence", row.title)
        assertEquals("Learn to drive", row.detail)
        assertEquals("step:1", row.ref)
        // Not on other days.
        assertTrue(TodayBuilder.build(planned, now.plusDays(1), TodayFixtures.zone).rows.none { it is RowUi.Thing })
    }

    @Test fun aBusySeasonPutsTheSmallestVersionFirst() {
        val (snap, now) = TodayFixtures.morning
        val busy = snap.copy(seasons = listOf(com.norgrove.tend.data.db.Season(1, "Extension build", com.norgrove.tend.rules.SeasonKind.BUSY, now.toLocalDate().minusDays(1), now.toLocalDate().plusDays(30), createdOn = now.toLocalDate())))
        val hero = TodayBuilder.build(busy, now, TodayFixtures.zone).hero as HeroUi.Anchor
        assertTrue(hero.smallestChosen)
    }
}
