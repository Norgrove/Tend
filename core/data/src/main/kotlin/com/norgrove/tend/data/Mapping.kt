package com.norgrove.tend.data

import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.db.AnchorWeek
import com.norgrove.tend.data.db.Project
import com.norgrove.tend.data.db.Season
import com.norgrove.tend.data.db.Step
import com.norgrove.tend.data.db.LooseEndItem
import com.norgrove.tend.data.db.UpkeepItem
import com.norgrove.tend.data.db.WakeRamp
import com.norgrove.tend.rules.LooseEnd
import com.norgrove.tend.rules.UpkeepSpec
import com.norgrove.tend.rules.AnchorSpec
import com.norgrove.tend.rules.DaySpec
import com.norgrove.tend.rules.Event
import com.norgrove.tend.rules.EventKind
import com.norgrove.tend.rules.RampState
import com.norgrove.tend.rules.WeekPattern
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

fun Anchor.toSpec(weeks: List<AnchorWeek> = emptyList()) = AnchorSpec(
    id = id, name = name, cue = cue, cueTime = cueTime, days = days, smallest = smallest,
    pausedUntil = pausedUntil, sortOrder = sortOrder, createdOn = createdOn,
    weekDays = weeks.filter { it.anchorId == id }.associate { it.weekStart to it.days },
)

fun List<DayPattern>.toWeek() = WeekPattern(
    associate { DayOfWeek.of(it.weekday) to DaySpec(DayOfWeek.of(it.weekday), it.type, it.fixedWake, it.commute) },
)

fun UpkeepItem.toSpec() = UpkeepSpec(id, name, everyDays, lastDone, needsBooking, sortOrder, createdOn)

fun LooseEndItem.toSpec() = LooseEnd(id, text, date, upkeepId)

fun WakeRamp.toState() = RampState(homeTarget = homeTarget, goal = goal, lastStepped = lastStepped, lastEvaluated = lastEvaluated)

fun RampState.toEntity() = WakeRamp(homeTarget = homeTarget, goal = goal, lastStepped = lastStepped, lastEvaluated = lastEvaluated)

fun Activity.toEvent(zone: ZoneId) = Event(
    anchorId = anchorId,
    kind = EventKind.valueOf(kind.name),
    at = LocalDateTime.ofInstant(at, zone),
    forDate = forDate,
    smallest = smallest,
    swapTo = swapTo,
    ref = ref,
    seq = id,
)

val ActivityKind.isState get() = this != ActivityKind.WOKE

fun Project.toSpec() = com.norgrove.tend.rules.ProjectSpec(id, name, state, targetDate, seasonId, nudgeOn)

fun Step.toSpec() = com.norgrove.tend.rules.StepSpec(id, projectId, sortOrder, text, doneOn, plannedOn)

fun Season.toSpec() = com.norgrove.tend.rules.SeasonSpec(id, name, kind, start, end, confirmed)
