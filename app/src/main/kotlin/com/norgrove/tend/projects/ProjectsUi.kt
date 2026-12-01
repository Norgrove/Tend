package com.norgrove.tend.projects

import androidx.compose.runtime.Immutable
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.Project
import com.norgrove.tend.data.db.Step
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.ProjectState
import com.norgrove.tend.rules.Projects
import com.norgrove.tend.rules.SeasonKind
import com.norgrove.tend.rules.Seasons
import com.norgrove.tend.rules.Timeline
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** A lane bar's look: a project's done stretch, what's ahead of it, or a season by kind. */
enum class BarTone { DONE, AHEAD, BUSY, TIME_OFF, OTHER }

@Immutable
data class LaneUi(val label: String, val bars: List<Pair<Float, Float>>, val tones: List<BarTone>)

@Immutable
data class TimelineUi(val months: List<String>, val lanes: List<LaneUi>, val currentMonth: Int = 0)

@Immutable
data class ProjectCardUi(val id: Long, val label: String?, val name: String, val line: String, val waiting: Boolean)

@Immutable
data class SeasonRowUi(val id: Long, val name: String, val detail: String)

@Immutable
data class ProjectsTabUi(
    val onTheGo: String? = null,
    val cards: List<ProjectCardUi> = emptyList(),
    val upNext: List<Pair<Long, String>> = emptyList(),
    val ahead: TimelineUi? = null,
    val seasons: List<SeasonRowUi> = emptyList(),
    val finished: List<Pair<Long, String>> = emptyList(),
)

/** The project screen, worked out from the database. */
@Immutable
data class ProjectUi(
    val id: Long,
    val label: String?,
    val name: String,
    val why: String,
    val state: ProjectState,
    val next: Step?,
    val waitingOn: String?,
    val waitingLine: String?,
    val nudgeLabel: String?,
    val stateLine: String?,
    val timeline: TimelineUi?,
    val done: List<Pair<String, String>>,
    val ifHard: String,
)

object ProjectsBuilder {
    private fun tone(kind: SeasonKind) = when (kind) {
        SeasonKind.BUSY -> BarTone.BUSY
        SeasonKind.TIME_OFF -> BarTone.TIME_OFF
        else -> BarTone.OTHER
    }

    fun short(d: LocalDate) = "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.UK)}"

    private fun timelineUi(t: Timeline, kinds: Map<String, SeasonKind>, projectLanes: Set<String>): TimelineUi = TimelineUi(
        t.months,
        t.lanes.map { l ->
            LaneUi(l.label, l.bars.map { it.start to it.end }, l.bars.map { b ->
                if (l.label in projectLanes) (if (b.done) BarTone.DONE else BarTone.AHEAD) else tone(kinds[l.label] ?: SeasonKind.FRESH_START)
            })
        },
    )

    fun tab(snap: TendSnapshot, today: LocalDate): ProjectsTabUi {
        val seasons = snap.seasonSpecs()
        val specs = snap.projects.map { it.toSpec() }
        val cards = snap.projects.filter { it.state == ProjectState.ACTIVE || it.state == ProjectState.WAITING }.map { p ->
            val next = Projects.nextStep(snap.steps.filter { it.projectId == p.id }.map { it.toSpec() })
            val line = when {
                p.state == ProjectState.WAITING -> "Waiting on ${p.waitingOn?.replaceFirstChar(Char::lowercase) ?: "something"}"
                next != null -> "Next: ${next.text.replaceFirstChar(Char::lowercase)}"
                else -> "What's next?"
            }
            ProjectCardUi(p.id, Projects.targetLabel(p.toSpec(), seasons, today), p.name, line, p.state == ProjectState.WAITING)
        }
        val upcoming = seasons.filter { !it.end.isBefore(today) }
        val ahead = if (upcoming.isEmpty()) null else timelineUi(Timeline.build(today, upcoming, null), upcoming.associate { it.name to it.kind }, emptySet())
        return ProjectsTabUi(
            onTheGo = Projects.onTheGo(specs),
            cards = cards,
            upNext = snap.projects.filter { it.state == ProjectState.UP_NEXT || it.state == ProjectState.RESTING }
                .map { it.id to (if (it.state == ProjectState.RESTING) "${it.name} · resting" else it.name) },
            ahead = ahead,
            seasons = upcoming.map { SeasonRowUi(it.id, it.name, "${Seasons.when_(it)} · ${it.kind.label}" + if (it.confirmed) "" else " · maybe") },
            finished = snap.projects.filter { it.state == ProjectState.DONE }.map { it.id to it.name },
        )
    }

    fun project(snap: TendSnapshot, id: Long, today: LocalDate): ProjectUi? {
        val p = snap.projects.firstOrNull { it.id == id } ?: return null
        val seasons = snap.seasonSpecs()
        val steps = snap.steps.filter { it.projectId == id }.sortedBy { it.sortOrder }
        val next = steps.firstOrNull { it.doneOn == null }
        val target = Projects.target(p.toSpec(), seasons)
        // The shape of it: this project's stretch from its start to its target, done so far in
        // the dark green, then the seasons it runs alongside.
        val timeline = target?.let {
            val laneName = p.name
            val start = minOf(p.createdOn, today)
            val t0 = Timeline.build(today, seasons.filter { s -> !s.start.isAfter(it) || s.id == p.seasonId }, it)
            val doneEnd = Timeline.position(t0, today)
            val bars = listOf(
                Timeline.Bar(Timeline.position(t0, start), maxOf(doneEnd, Timeline.position(t0, start) + 0.04f), done = true),
                Timeline.Bar(doneEnd, maxOf(Timeline.position(t0, it.plusDays(1)), doneEnd + 0.04f), done = false),
            )
            val t = t0.copy(lanes = listOf(Timeline.Lane(laneName, bars)) + t0.lanes)
            timelineUi(t, seasons.associate { s -> s.name to s.kind }, setOf(laneName))
        }
        val stateLine = when (p.state) {
            ProjectState.RESTING -> "Since ${Copy.dayMonth(p.changedOn)}"
            ProjectState.DONE -> "Finished ${Copy.dayMonth(p.changedOn)}"
            ProjectState.UP_NEXT -> "Ready when you are"
            else -> null
        }
        return ProjectUi(
            id = p.id,
            label = Projects.targetLabel(p.toSpec(), seasons, today),
            name = p.name,
            why = p.why,
            state = p.state,
            next = next,
            waitingOn = p.waitingOn,
            waitingLine = p.waitingSince?.let { "Since ${Copy.dayMonth(it)}. Nothing to do until it lands." },
            nudgeLabel = p.nudgeOn?.let { "Nudge ${short(it)}" },
            stateLine = stateLine,
            timeline = timeline,
            done = steps.filter { it.doneOn != null }.map { it.text to short(it.doneOn!!) },
            ifHard = p.ifHard,
        )
    }

    /** Obstacles to name in setup: the busy seasons ahead, then common ones, each with a ready plan. */
    fun obstacles(snap: TendSnapshot, today: LocalDate): List<Pair<String, String>> = buildList {
        snap.seasonSpecs().filter { it.kind == SeasonKind.BUSY && !it.end.isBefore(today) }.forEach { s ->
            val n = s.name.replaceFirstChar(Char::lowercase)
            add("The $n takes over" to "If the $n takes over, I'll do the smallest step at Sennight.")
        }
        add("Finding the time" to "If time runs short, I'll do one small step at Sennight.")
        add("Booking things feels like a faff" to "If booking feels like a faff, I'll do one booking during Sennight.")
        add("Losing steam" to "If I lose steam, I'll rest it for a while and pick it back up.")
        add("Something else" to "If something gets in the way, I'll pick the next step back up at Sennight.")
    }

    fun newProject(name: String, why: String, choice: Projects.WhenChoice?, obstacle: String, ifHard: String, today: LocalDate, state: ProjectState) = Project(
        name = name.trim(), why = why.trim(), state = state, targetDate = choice?.target.takeIf { choice?.seasonId == null },
        seasonId = choice?.seasonId, obstacle = obstacle, ifHard = ifHard.trim(), createdOn = today, changedOn = today,
    )
}
