package com.norgrove.tend.data

import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.db.Profile
import com.norgrove.tend.data.db.UpkeepItem
import com.norgrove.tend.data.db.WakeRamp
import com.norgrove.tend.rules.DayType
import com.norgrove.tend.rules.WakeRamp as Ramp
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalTime

/** Jake's real week, from the phase 1 brief. The defaults in first-run setup, all editable. */
object Seed {
    const val NAME = "Jake"

    fun profile() = Profile(name = NAME, startedOn = null)

    fun week(): List<DayPattern> = listOf(
        DayPattern(1, DayType.HOME, null),
        DayPattern(2, DayType.OFFICE, Ramp.GOAL, commute = "Cycle"),
        DayPattern(3, DayType.OFFICE, Ramp.GOAL, commute = "Cycle"),
        DayPattern(4, DayType.HOME, null),
        DayPattern(5, DayType.HOME, null),
        DayPattern(6, DayType.WEEKEND, null),
        DayPattern(7, DayType.WEEKEND, null),
    )

    fun ramp() = WakeRamp(homeTarget = Ramp.START, goal = Ramp.GOAL, lastStepped = null)

    /**
     * The starting upkeep, from the foundations: a haircut every 6 weeks (booked ahead) and
     * manscaping every 2 weeks. When each was last done isn't known, so it's left empty.
     */
    fun upkeep(today: LocalDate) = listOf(
        UpkeepItem(name = "Haircut", everyDays = 42, lastDone = null, needsBooking = true, sortOrder = 0, createdOn = today),
        UpkeepItem(name = "Manscaping", everyDays = 14, lastDone = null, sortOrder = 1, createdOn = today),
    )

    fun anchors(today: LocalDate): List<Anchor> {
        val every = DayOfWeek.entries.toSet()
        return listOf(
            Anchor(1, "Gym", "finish lunch", LocalTime.of(12, 30), setOf(MONDAY, THURSDAY, FRIDAY), "10 minutes", null, 0, "go to the gym", today),
            Anchor(2, "Read", "get into bed", null, every, "One page", null, 1, "read", today),
            Anchor(3, "Wind down", "it's 22:30", LocalTime.of(22, 30), every, "Phone away", null, 2, "wind down", today),
            Anchor(4, "Pack for tomorrow", "finish dinner", LocalTime.of(19, 30), setOf(MONDAY, TUESDAY), "Just the cycling kit", null, 3, "pack for tomorrow", today),
            Anchor(5, "Touch rugby", "Wednesday evening", null, setOf(WEDNESDAY), "", LocalDate.of(2027, 1, 1), 4, "play touch rugby", today),
        )
    }
}
