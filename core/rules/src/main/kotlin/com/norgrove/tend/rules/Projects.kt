package com.norgrove.tend.rules

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Active is on the go; up next is waiting its turn; waiting is on something else; resting is paused; done is done. */
enum class ProjectState { ACTIVE, UP_NEXT, WAITING, RESTING, DONE }

/** A goal with an end: "Learn to drive, by April". */
data class ProjectSpec(
    val id: Long,
    val name: String,
    val state: ProjectState,
    /** A plain target date, or null when it's pinned to a season or someday. */
    val targetDate: LocalDate? = null,
    /** "During the sabbatical": the target follows the season if it moves. */
    val seasonId: Long? = null,
    val nudgeOn: LocalDate? = null,
)

/** One action inside a project. Stored in full, shown one at a time. */
data class StepSpec(
    val id: Long,
    val projectId: Long,
    val order: Int,
    val text: String,
    val doneOn: LocalDate? = null,
    /** Given a day in Sennight: it shows on Week, then on Today that day. */
    val plannedOn: LocalDate? = null,
) {
    val isDone get() = doneOn != null
}

object Projects {
    /** One on the go is the default, two is fine; a third gets a kind prompt, never a block. */
    const val COMFORTABLE = 2

    fun ref(stepId: Long) = "step:$stepId"

    fun target(p: ProjectSpec, seasons: List<SeasonSpec>): LocalDate? =
        p.seasonId?.let { id -> seasons.firstOrNull { it.id == id }?.start } ?: p.targetDate

    /** "By April", or "By April 2028" when it isn't within the next year. Null for someday. */
    fun targetLabel(p: ProjectSpec, seasons: List<SeasonSpec>, today: LocalDate): String? {
        val t = target(p, seasons) ?: return null
        val month = t.month.getDisplayName(TextStyle.FULL, Locale.UK)
        return if (t.isAfter(today.plusMonths(11).withDayOfMonth(today.plusMonths(11).lengthOfMonth()))) "By $month ${t.year}" else "By $month"
    }

    data class WhenChoice(val label: String, val target: LocalDate?, val seasonId: Long? = null)

    /** "Roughly when by?": soon, a few months, during an upcoming time off, or someday. */
    fun whenChoices(today: LocalDate, seasons: List<SeasonSpec>): List<WhenChoice> = buildList {
        add(WhenChoice("In the next month", today.plusMonths(1)))
        add(WhenChoice("In a few months", today.plusMonths(3)))
        seasons.filter { it.kind == SeasonKind.TIME_OFF && it.end.isAfter(today) }.sortedBy { it.start }.forEach { s ->
            add(WhenChoice("${s.start.month.getDisplayName(TextStyle.FULL, Locale.UK)}, during my ${s.name.replaceFirstChar(Char::lowercase)}", s.start, s.id))
        }
        add(WhenChoice("No date, just someday", null))
    }

    fun active(projects: List<ProjectSpec>) = projects.filter { it.state == ProjectState.ACTIVE }

    fun needsLimitPrompt(projects: List<ProjectSpec>): Boolean = active(projects).size >= COMFORTABLE

    /** "1 on the go": active and waiting projects, which are both still underway. */
    fun onTheGo(projects: List<ProjectSpec>): String? {
        val n = projects.count { it.state == ProjectState.ACTIVE || it.state == ProjectState.WAITING }
        return if (n == 0) null else "$n on the go"
    }

    fun nextStep(steps: List<StepSpec>): StepSpec? = steps.sortedBy { it.order }.firstOrNull { !it.isDone }

    fun waitingIsDue(p: ProjectSpec, today: LocalDate): Boolean = p.state == ProjectState.WAITING && p.nudgeOn != null && !today.isBefore(p.nudgeOn)

    /** Resting projects come up in Sennight once a month: the first Sunday of the month. */
    fun restingCheckIn(sennightDay: LocalDate): Boolean = sennightDay.dayOfMonth <= 7

    fun plannedOn(date: LocalDate, steps: List<StepSpec>): List<StepSpec> = steps.filter { it.plannedOn == date && !it.isDone }
}
