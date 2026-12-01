package com.norgrove.tend.widget

import com.norgrove.tend.data.Seed
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Via
import com.norgrove.tend.data.toState
import java.time.LocalDate
import java.time.ZoneId

/** Thursday 3 December 2026, from the seed week, as in the renders. */
object WidgetFixtures {
    val zone: ZoneId = ZoneId.of("Europe/London")
    val thursday: LocalDate = LocalDate.of(2026, 12, 3)
    private val monday = LocalDate.of(2026, 11, 30)
    private val started = LocalDate.of(2026, 11, 23)
    private var id = 1L

    fun done(anchor: Long, date: LocalDate, h: Int = 21) =
        Activity(id++, anchor, ActivityKind.DONE, date.atTime(h, 0).atZone(zone).toInstant(), Via.APP, false, date)

    private fun allDone(date: LocalDate) =
        Seed.anchors(started).filter { date.dayOfWeek in it.days && it.pausedUntil == null }.map { done(it.id, date) }

    fun snapshot(extra: List<Activity> = emptyList()) = TendSnapshot(
        profile = Seed.profile().copy(startedOn = started),
        ramp = Seed.ramp().toState(),
        week = Seed.week(),
        anchors = Seed.anchors(started),
        activities = allDone(monday) + allDone(monday.plusDays(1)) + extra,
    )

    fun allDoneToday() = snapshot(allDone(thursday))
}
