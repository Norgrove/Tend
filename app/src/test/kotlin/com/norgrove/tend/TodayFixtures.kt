package com.norgrove.tend

import com.norgrove.tend.data.Seed
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Via
import com.norgrove.tend.data.toState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The states in the renders, built from data through the real rules. Thursday 3 December 2026. */
object TodayFixtures {
    val zone: ZoneId = ZoneId.of("Europe/London")
    val thursday: LocalDate = LocalDate.of(2026, 12, 3)
    val monday: LocalDate = LocalDate.of(2026, 11, 30)
    private val started = LocalDate.of(2026, 11, 23)

    private var nextId = 1L

    private fun act(anchorId: Long?, kind: ActivityKind, date: LocalDate, h: Int, m: Int, smallest: Boolean = false, via: Via = Via.APP) =
        Activity(nextId++, anchorId, kind, date.atTime(h, m).atZone(zone).toInstant(), via, smallest, date)

    private fun allDone(date: LocalDate): List<Activity> {
        val ids = Seed.anchors(started).filter { date.dayOfWeek in it.days && it.pausedUntil == null }.map { it.id }
        return ids.map { act(it, ActivityKind.DONE, date, 21, 0) }
    }

    private fun snapshot(activities: List<Activity>) = TendSnapshot(
        profile = Seed.profile().copy(startedOn = started),
        ramp = Seed.ramp().toState(),
        week = Seed.week(),
        anchors = Seed.anchors(started),
        activities = activities,
    )

    /** Morning: Monday and Tuesday done, woke at 6:52, Gym next. */
    val morning: Pair<TendSnapshot, LocalDateTime> =
        snapshot(allDone(monday) + allDone(monday.plusDays(1)) + act(null, ActivityKind.WOKE, thursday, 6, 52, via = Via.HEALTH)) to
            thursday.atTime(9, 0)

    /** Evening: Gym done at 12:40, Wind down next. */
    val evening: Pair<TendSnapshot, LocalDateTime> =
        snapshot(
            allDone(monday) + allDone(monday.plusDays(1)) +
                act(null, ActivityKind.WOKE, thursday, 6, 52, via = Via.HEALTH) +
                act(1, ActivityKind.DONE, thursday, 12, 40),
        ) to thursday.atTime(21, 40)

    /** Back at it: nothing Tuesday or Wednesday, then the ten-minute gym. */
    val comeback: Pair<TendSnapshot, LocalDateTime> =
        snapshot(
            allDone(monday) +
                act(null, ActivityKind.WOKE, thursday, 7, 58, via = Via.HEALTH) +
                act(1, ActivityKind.DONE, thursday, 12, 40, smallest = true),
        ) to thursday.atTime(15, 0)

    /** Everything done. */
    val allDoneToday: Pair<TendSnapshot, LocalDateTime> =
        snapshot(allDone(monday) + allDone(monday.plusDays(1)) + allDone(thursday) + act(null, ActivityKind.WOKE, thursday, 6, 52, via = Via.HEALTH)) to
            thursday.atTime(23, 40)

    /** Jake's upkeep as in the renders: a haircut last done on 26 October, manscaping due Sunday. */
    val upkeep = listOf(
        com.norgrove.tend.data.db.UpkeepItem(1, "Haircut", 42, LocalDate.of(2026, 10, 26), needsBooking = true, sortOrder = 0, createdOn = started),
        com.norgrove.tend.data.db.UpkeepItem(2, "Manscaping", 14, LocalDate.of(2026, 11, 22), sortOrder = 1, createdOn = started),
    )

    fun thought(id: Long, text: String, date: LocalDate, h: Int) =
        com.norgrove.tend.data.db.Thought(id, text, date.atTime(h, 0).atZone(zone).toInstant())

    val thoughts = listOf(
        thought(2, "Check when touch rugby restarts", thursday, 9),
        thought(1, "Look up the provisional licence form", monday, 20),
    )

    /** Week on Thursday morning, with upkeep. */
    val week: Pair<TendSnapshot, LocalDateTime> = morning.first.copy(upkeep = upkeep) to morning.second

    /**
     * Sunday 6 December at 17:00, the week in the Sennight renders: up on time four weekdays,
     * the gym twice with a comeback on Thursday, reading most nights.
     */
    val sennight: Pair<TendSnapshot, LocalDateTime> by lazy {
        fun woke(d: LocalDate, h: Int, m: Int) = act(null, ActivityKind.WOKE, d, h, m, via = Via.HEALTH)
        val d = { n: Long -> monday.plusDays(n) }
        val acts = listOf(
            woke(LocalDate.of(2026, 11, 26), 7, 45), woke(LocalDate.of(2026, 11, 27), 8, 10),
            woke(d(0), 7, 50), woke(d(1), 6, 35), woke(d(2), 7, 10), woke(d(3), 7, 40), woke(d(4), 7, 55),
            act(1, ActivityKind.DONE, d(0), 12, 40), act(2, ActivityKind.DONE, d(0), 23, 0),
            act(1, ActivityKind.DONE, d(3), 12, 40), act(2, ActivityKind.DONE, d(3), 23, 0),
            act(2, ActivityKind.DONE, d(4), 23, 0), act(2, ActivityKind.DONE, d(5), 23, 0),
        )
        snapshot(acts).copy(upkeep = upkeep) to LocalDate.of(2026, 12, 6).atTime(17, 0)
    }
}
