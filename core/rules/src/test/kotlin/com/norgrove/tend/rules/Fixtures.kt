package com.norgrove.tend.rules

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Jake's real week, from the phase 1 brief. */
object Fixtures {
    val sixThirty: LocalTime = LocalTime.of(6, 30)

    val pattern = WeekPattern(
        mapOf(
            MONDAY to DaySpec(MONDAY, DayType.HOME),
            TUESDAY to DaySpec(TUESDAY, DayType.OFFICE, sixThirty),
            WEDNESDAY to DaySpec(WEDNESDAY, DayType.OFFICE, sixThirty),
            THURSDAY to DaySpec(THURSDAY, DayType.HOME),
            FRIDAY to DaySpec(FRIDAY, DayType.HOME),
            SATURDAY to DaySpec(SATURDAY, DayType.WEEKEND),
            SUNDAY to DaySpec(SUNDAY, DayType.WEEKEND),
        ),
    )

    val every = java.time.DayOfWeek.entries.toSet()

    val gym = AnchorSpec(1, "Gym", "finish lunch", LocalTime.of(12, 30), setOf(MONDAY, THURSDAY, FRIDAY), "10 minutes", sortOrder = 0)
    val read = AnchorSpec(2, "Read", "get into bed", null, every, "One page", sortOrder = 1)
    val windDown = AnchorSpec(3, "Wind down", "it's 22:30", LocalTime.of(22, 30), every, "Phone away", sortOrder = 2)
    val pack = AnchorSpec(4, "Pack for tomorrow", "finish dinner", LocalTime.of(19, 30), setOf(MONDAY, TUESDAY), "Just the cycling kit", sortOrder = 3)
    val rugby = AnchorSpec(5, "Touch rugby", "Wednesday evening", null, setOf(WEDNESDAY), "", pausedUntil = LocalDate.of(2027, 1, 1), sortOrder = 4)

    val anchors = listOf(gym, read, windDown, pack, rugby)

    /** Thursday 3 December 2026, the day in the renders. */
    val thursday: LocalDate = LocalDate.of(2026, 12, 3)

    fun at(date: LocalDate, h: Int, m: Int = 0): LocalDateTime = date.atTime(h, m)

    fun done(a: AnchorSpec, date: LocalDate, h: Int = 12, m: Int = 0, smallest: Boolean = false, seq: Long = 0) =
        Event(a.id, EventKind.DONE, at(date, h, m), date, smallest = smallest, seq = seq)

    fun undone(a: AnchorSpec, date: LocalDate, h: Int = 12, m: Int = 1, seq: Long = 0) =
        Event(a.id, EventKind.UNDONE, at(date, h, m), date, seq = seq)

    fun woke(date: LocalDate, h: Int, m: Int) = Event(null, EventKind.WOKE, at(date, h, m), date)
}
