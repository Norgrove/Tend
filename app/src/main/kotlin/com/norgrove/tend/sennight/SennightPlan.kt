package com.norgrove.tend.sennight

import androidx.compose.runtime.Immutable
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.data.toWeek
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.rules.Sennight
import com.norgrove.tend.rules.Upkeep
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The steps of Sennight, in their fixed order. Each only shows when it has something in it. */
enum class Step { INTRO, FEEL, HELPED, PACK, UPKEEP, PROJECTS, COMES_BACK, AHEAD, NEXT_WEEK, SORTED }

@Immutable
data class UpkeepDue(val id: Long, val name: String, val detail: String, val needsBooking: Boolean)

/** An active project's next step, ready to be given a day. */
@Immutable
data class ProjectStepUi(val projectId: Long, val projectName: String, val step: com.norgrove.tend.data.db.Step)

@Immutable
data class SeasonCheckUi(val id: Long, val question: String)

@Immutable
data class Planned(val anchorId: Long, val name: String, val days: Set<DayOfWeek>)

/** What this week's Sennight has to say, worked out once when it opens. */
@Immutable
data class SennightPlan(
    val today: LocalDate,
    val weekStart: LocalDate,
    val nextMonday: LocalDate,
    val dateLine: String,
    val summary: List<String>,
    val packing: Sennight.Packing?,
    val upkeep: List<UpkeepDue>,
    val thoughts: List<Thought>,
    val planned: List<Planned>,
    val wake: Sennight.Wake,
    val currentWake: LocalTime,
    val projectSteps: List<ProjectStepUi> = emptyList(),
    val resting: List<Pair<Long, String>> = emptyList(),
    val seasonChecks: List<SeasonCheckUi> = emptyList(),
    val comingUp: String? = null,
    val busy: Boolean = false,
    /** Now and then, one kept thought from a while ago, to keep or let go (phase 6). */
    val comingBack: Thought? = null,
) {
    /** The steps that have something in them. Sorting thoughts lives inside the upkeep step. */
    val steps: List<Step> = buildList {
        add(Step.INTRO); add(Step.FEEL)
        // A busy season asks for less: the reflection question can wait.
        if (!busy) add(Step.HELPED)
        if (packing != null) add(Step.PACK)
        if (upkeep.isNotEmpty() || thoughts.isNotEmpty()) add(Step.UPKEEP)
        if (projectSteps.isNotEmpty() || resting.isNotEmpty()) add(Step.PROJECTS)
        if (comingBack != null) add(Step.COMES_BACK)
        add(Step.AHEAD)
        add(Step.NEXT_WEEK); add(Step.SORTED)
    }

    companion object {
        fun build(snap: TendSnapshot, thoughts: List<Thought>, now: LocalDateTime, zone: ZoneId, comingBack: Thought? = null): SennightPlan {
            val today = now.toLocalDate()
            val sunday = Sennight.dayOf(today)
            val nextMonday = Sennight.nextWeekStart(today)
            val pattern = snap.pattern()
            val events = snap.activities.map { it.toEvent(zone) }
            val anchors = snap.anchorSpecs()
            val wakes = snap.activities.filter { it.kind == ActivityKind.WOKE }.groupBy { it.forDate }
                .mapValues { (_, v) -> v.maxBy { it.id }.at.atZone(zone).toLocalTime() }
            // Upkeep due by the end of next week, so it can be booked or done in time.
            val upkeep = snap.upkeep.map { it.toSpec() }
                .filter { Upkeep.dueBy(it, events, nextMonday.plusDays(6)) }
                .map { UpkeepDue(it.id, it.name, Upkeep.detail(it, events, today), it.needsBooking) }
            return SennightPlan(
                today = today,
                weekStart = Sennight.weekStart(today),
                nextMonday = nextMonday,
                dateLine = Sennight.dateLine(sunday),
                summary = Sennight.summary(today, pattern, snap.ramp, anchors, events, wakes, snap.profile?.startedOn ?: today),
                packing = Sennight.packing(nextMonday, pattern),
                upkeep = upkeep,
                thoughts = thoughts,
                planned = Sennight.planned(anchors, nextMonday).map { Planned(it.id, it.name, it.daysOn(nextMonday)) },
                // Time off holds the wake time: nothing to step while the days are your own.
                wake = if (com.norgrove.tend.rules.Seasons.on(nextMonday, snap.seasonSpecs(), com.norgrove.tend.rules.SeasonKind.TIME_OFF) != null) {
                    Sennight.Wake(snap.ramp.homeTarget, "It's time off, so this holds at ${com.norgrove.tend.rules.Copy.time(snap.ramp.homeTarget)}.")
                } else {
                    Sennight.wake(snap.ramp, pattern, wakes, sunday)
                },
                currentWake = snap.ramp.homeTarget,
                projectSteps = snap.projects.filter { it.state == com.norgrove.tend.rules.ProjectState.ACTIVE }.mapNotNull { p ->
                    snap.steps.filter { it.projectId == p.id && it.doneOn == null }.minByOrNull { it.sortOrder }?.let { ProjectStepUi(p.id, p.name, it) }
                },
                resting = if (com.norgrove.tend.rules.Projects.restingCheckIn(sunday)) {
                    snap.projects.filter { it.state == com.norgrove.tend.rules.ProjectState.RESTING }.map { it.id to it.name }
                } else emptyList(),
                // "Maybe" seasons get a monthly "still on?", in the first Sennight of the month.
                seasonChecks = if (sunday.dayOfMonth <= 7) {
                    snap.seasons.filter { !it.confirmed && it.end.isAfter(today) }.map {
                        SeasonCheckUi(it.id, "Still on for ${com.norgrove.tend.rules.Seasons.when_(it.toSpec())}?")
                    }
                } else emptyList(),
                comingUp = com.norgrove.tend.rules.Seasons.comingUp(today, snap.seasonSpecs()),
                busy = com.norgrove.tend.rules.Seasons.isBusy(nextMonday, snap.seasonSpecs()),
                comingBack = comingBack,
            )
        }
    }
}
