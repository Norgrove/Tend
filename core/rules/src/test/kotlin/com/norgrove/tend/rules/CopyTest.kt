package com.norgrove.tend.rules

import com.norgrove.tend.rules.Fixtures.gym
import com.norgrove.tend.rules.Fixtures.pack
import com.norgrove.tend.rules.Fixtures.read
import com.norgrove.tend.rules.Fixtures.windDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class CopyTest {
    @Test fun greetingsFollowTheClock() {
        assertEquals(Copy.Greeting("Good morning", "Morning"), Copy.greeting(LocalTime.of(9, 0)))
        assertEquals(Copy.Greeting("Good afternoon", "Afternoon"), Copy.greeting(LocalTime.of(12, 0)))
        assertEquals(Copy.Greeting("Good evening", "Evening"), Copy.greeting(LocalTime.of(18, 0)))
    }

    @Test fun heroLines() {
        assertEquals("After lunch. Ten minutes still counts.", Copy.heroLine(gym))
        assertEquals("When you get into bed. One page still counts.", Copy.heroLine(read))
        assertEquals("Phone away.", Copy.heroLine(windDown))
        assertEquals("After dinner. Just the cycling kit.", Copy.heroLine(pack))
    }

    @Test fun smallestVersions() {
        assertEquals("10 min version", Copy.smallestButton(gym))
        assertNull(Copy.smallestButton(read))
        assertEquals("Ten minutes. Still counts.", Copy.smallestChosen(gym))
        assertEquals("Do the ten-minute version", Copy.smallestTitle(gym))
        assertEquals("Do the smallest version", Copy.smallestTitle(read))
    }

    @Test fun rowCues() {
        assertEquals("12:30", Copy.rowCue(gym))
        assertEquals("In bed", Copy.rowCue(read))
        assertEquals("22:30", Copy.rowCue(windDown))
        assertEquals("12:30 · after lunch", Copy.sheetSubtitle(gym))
        assertEquals("In bed", Copy.sheetSubtitle(read))
        assertEquals("22:30", Copy.sheetSubtitle(windDown))
    }

    @Test fun cueChipsAndSentences() {
        assertEquals("After lunch", Cues.label("finish lunch"))
        assertEquals("After locking the bike", Cues.label("lock the bike"))
        assertEquals("When I get into bed", Cues.label("get into bed"))
        assertEquals("When I finish lunch, I'll go to the gym.", Copy.statement("finish lunch", "go to the gym"))
        assertEquals("At 7:15, I'll stretch.", Copy.statement("it's 7:15", "stretch"))
    }

    @Test fun daysReadNaturally() {
        assertEquals("Monday, Thursday and Friday", Copy.days(gym.days))
        assertEquals("Every day", Copy.days(read.days))
        assertEquals("Weekdays", Copy.days(java.time.DayOfWeek.entries.take(5).toSet()))
    }

    @Test fun wakeAsidesOnlyWhenGood() {
        val d = Fixtures.thursday
        assertTrue(Copy.wakeLine(d, LocalTime.of(6, 52), good = true).startsWith("6:52 · "))
        assertEquals("9:10", Copy.wakeLine(d, LocalTime.of(9, 10), good = false))
    }

    @Test fun doneDetail() {
        assertEquals("12:40 · 10 min", Copy.doneDetail(gym, LocalTime.of(12, 40), smallest = true))
        assertEquals("12:40", Copy.doneDetail(gym, LocalTime.of(12, 40), smallest = false))
    }

    @Test fun widgetLines() {
        assertEquals("10 minutes counts", Copy.widgetLine(gym))
        assertEquals("One page counts", Copy.widgetLine(read))
        assertEquals("Phone away.", Copy.widgetLine(windDown))
        assertEquals("Tomorrow · 12:30", Copy.tomorrowLabel(gym))
        assertEquals("Tomorrow", Copy.tomorrowLabel(read))
    }

    @Test fun whenAThoughtWasSaved() {
        val now = Fixtures.thursday.atTime(18, 0)
        assertEquals("Today, 9:02", Copy.savedWhen(Fixtures.thursday.atTime(9, 2), now))
        assertEquals("Yesterday", Copy.savedWhen(now.minusDays(1), now))
        assertEquals("Monday", Copy.savedWhen(now.minusDays(3), now))
        assertEquals("26 November", Copy.savedWhen(now.minusDays(7), now))
    }

    @Test fun noShamingWordsAnywhere() {
        val banned = listOf("streak", "missed", "failed", "skip", "lazy", "crush", "grind", "beast", "discipline")
        val all = Copy.wakeAsides + listOf(Copy.heroLine(gym), Copy.ALL_DONE, Copy.COMEBACK_TITLE, Copy.COMEBACK_LINE, Copy.THOUGHT_SAVED, Copy.WAITING_FOR_SENNIGHT)
        all.forEach { line -> banned.forEach { assertTrue("$line contains $it", !line.lowercase().contains(it)) } }
    }
}
