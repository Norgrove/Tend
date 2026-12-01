package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProjectsTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val sabbatical = SeasonSpec(1, "Sabbatical", SeasonKind.TIME_OFF, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 30))
    private val extension = SeasonSpec(2, "Extension build", SeasonKind.BUSY, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 31))

    private fun project(id: Long, state: ProjectState = ProjectState.ACTIVE, target: LocalDate? = LocalDate.of(2027, 4, 1), seasonId: Long? = null) =
        ProjectSpec(id, "Project $id", state, target, seasonId)

    @Test fun targetLabels() {
        assertEquals("By April", Projects.targetLabel(project(1), emptyList(), today))
        assertEquals("By April 2028", Projects.targetLabel(project(1, target = LocalDate.of(2028, 4, 1)), emptyList(), today))
        assertNull(Projects.targetLabel(project(1, target = null), emptyList(), today))
    }

    @Test fun aPinnedProjectFollowsItsSeason() {
        val pinned = project(1, target = null, seasonId = 1)
        assertEquals(LocalDate.of(2027, 4, 1), Projects.target(pinned, listOf(sabbatical)))
        // If the sabbatical moves, the project moves with it.
        val moved = sabbatical.copy(start = LocalDate.of(2027, 5, 1), end = LocalDate.of(2027, 5, 31))
        assertEquals("By May", Projects.targetLabel(pinned, listOf(moved), today))
    }

    @Test fun whenByChoices() {
        val choices = Projects.whenChoices(today, listOf(sabbatical, extension))
        assertEquals(listOf("In the next month", "In a few months", "April, during my sabbatical", "No date, just someday"), choices.map { it.label })
        assertEquals(LocalDate.of(2027, 1, 3), choices[0].target)
        assertEquals(LocalDate.of(2027, 3, 3), choices[1].target)
        assertEquals(1L, choices[2].seasonId)
        assertNull(choices[3].target)
    }

    @Test fun oneOnTheGoIsTheDefaultAndTwoIsFine() {
        assertFalse(Projects.needsLimitPrompt(listOf(project(1))))
        assertTrue(Projects.needsLimitPrompt(listOf(project(1), project(2))))
        // Waiting and resting projects don't count as active.
        assertFalse(Projects.needsLimitPrompt(listOf(project(1), project(2, ProjectState.WAITING), project(3, ProjectState.RESTING))))
        assertEquals("1 on the go", Projects.onTheGo(listOf(project(1), project(2, ProjectState.UP_NEXT))))
        assertEquals("2 on the go", Projects.onTheGo(listOf(project(1), project(2, ProjectState.WAITING))))
        assertNull(Projects.onTheGo(emptyList()))
    }

    @Test fun nextStepIsTheFirstNotDone() {
        val steps = listOf(StepSpec(1, 1, 0, "Check you have a provisional licence", doneOn = today), StepSpec(2, 1, 1, "Book your theory test"))
        assertEquals("Book your theory test", Projects.nextStep(steps)?.text)
        assertNull(Projects.nextStep(steps.map { it.copy(doneOn = today) }))
    }

    @Test fun waitingComesBackOnItsNudgeDate() {
        val waiting = project(1, ProjectState.WAITING).copy(nudgeOn = LocalDate.of(2026, 12, 17))
        assertFalse(Projects.waitingIsDue(waiting, LocalDate.of(2026, 12, 16)))
        assertTrue(Projects.waitingIsDue(waiting, LocalDate.of(2026, 12, 17)))
    }

    @Test fun restingIsCheckedOnInTheFirstSennightOfAMonth() {
        assertTrue(Projects.restingCheckIn(LocalDate.of(2026, 12, 6)))
        assertFalse(Projects.restingCheckIn(LocalDate.of(2026, 12, 13)))
        assertTrue(Projects.restingCheckIn(LocalDate.of(2027, 1, 3)))
    }

    @Test fun stepsGivenADayShowThatDay() {
        val steps = listOf(StepSpec(1, 1, 0, "Check you have a provisional licence", plannedOn = today), StepSpec(2, 1, 1, "Book your theory test"))
        assertEquals(listOf(1L), Projects.plannedOn(today, steps).map { it.id })
        assertTrue(Projects.plannedOn(today.plusDays(1), steps).isEmpty())
    }
}
