package com.norgrove.tend.data

import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.db.Profile
import com.norgrove.tend.data.db.TendDao
import com.norgrove.tend.data.db.Via
import com.norgrove.tend.data.db.AnchorWeek
import com.norgrove.tend.data.db.CheckIn
import com.norgrove.tend.data.db.LooseEndItem
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.db.UpkeepItem
import com.norgrove.tend.data.db.Project
import com.norgrove.tend.data.db.Season
import com.norgrove.tend.data.db.Step
import com.norgrove.tend.rules.AnchorSpec
import com.norgrove.tend.rules.LooseEnds
import com.norgrove.tend.rules.Upkeep
import com.norgrove.tend.rules.RampState
import com.norgrove.tend.rules.WakeRamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the screens need, read together so they always agree. */
data class TendSnapshot(
    val profile: Profile?,
    val ramp: RampState,
    val week: List<DayPattern>,
    val anchors: List<Anchor>,
    val activities: List<Activity>,
    val upkeep: List<UpkeepItem> = emptyList(),
    val looseEnds: List<LooseEndItem> = emptyList(),
    val anchorWeeks: List<AnchorWeek> = emptyList(),
    val projects: List<Project> = emptyList(),
    val steps: List<Step> = emptyList(),
    val seasons: List<Season> = emptyList(),
) {
    fun seasonSpecs() = seasons.map { it.toSpec() }

    /** The week pattern with time-off seasons turning office days into home days. */
    fun pattern() = com.norgrove.tend.rules.Seasons.pattern(week.toWeek(), seasonSpecs())

    /** Anchors for the rules, with any days chosen in Sennight for a week. */
    fun anchorSpecs(): List<AnchorSpec> = anchors.map { it.toSpec(anchorWeeks) }

    /** Anchors for a given day, paused if an away season covers it. */
    fun anchorSpecsOn(date: LocalDate): List<AnchorSpec> = com.norgrove.tend.rules.Seasons.anchors(anchorSpecs(), seasonSpecs(), date)
}

/**
 * The single way in and out of the database. Screens, workers and the notification read from
 * it; only the rules engine and Jake's taps write to it.
 */
@Singleton
class TendRepository @Inject constructor(
    private val dao: TendDao,
    private val clock: Clock,
) {
    val zone: ZoneId get() = clock.zone

    fun today(): LocalDate = LocalDate.now(clock)

    fun now(): Instant = clock.instant()

    /** How much of the log the screens look at. Comfortably more than the comeback and ramp need. */
    private val window = 70L

    fun snapshot(): Flow<TendSnapshot> = combine(
        combine(
            dao.profile(),
            dao.ramp(),
            dao.dayPatterns(),
            dao.anchors(),
            dao.activitiesSince(today().minusDays(window)),
        ) { profile, ramp, week, anchors, activities ->
            TendSnapshot(profile, (ramp ?: Seed.ramp()).toState(), week.ifEmpty { Seed.week() }, anchors, activities)
        },
        dao.upkeep(),
        dao.looseEndsSince(today().minusDays(window)),
        dao.anchorWeeksSince(today().minusDays(window)),
        combine(dao.projects(), dao.steps(), dao.seasons()) { p, st, se -> Triple(p, st, se) },
    ) { snap, upkeep, ends, weeks, (projects, steps, seasons) ->
        snap.copy(upkeep = upkeep, looseEnds = ends, anchorWeeks = weeks, projects = projects, steps = steps, seasons = seasons)
    }.distinctUntilChanged()

    suspend fun snapshotNow(): TendSnapshot = TendSnapshot(
        dao.profileNow(),
        (dao.rampNow() ?: Seed.ramp()).toState(),
        dao.dayPatternsNow().ifEmpty { Seed.week() },
        dao.anchorsNow(),
        dao.activitiesSinceNow(today().minusDays(window)),
        dao.allUpkeep().filter { it.retiredOn == null },
        dao.looseEndsSinceNow(today().minusDays(window)),
        dao.anchorWeeksSinceNow(today().minusDays(window)),
        dao.projectsNow(),
        dao.stepsNow(),
        dao.seasonsNow(),
    )

    fun isSetUp(): Flow<Boolean?> = dao.profile().map { it?.startedOn != null }

    fun profile(): Flow<Profile?> = dao.profile()

    fun anchors(): Flow<List<Anchor>> = dao.anchors()

    fun week(): Flow<List<DayPattern>> = dao.dayPatterns().map { it.ifEmpty { Seed.week() } }

    fun ramp(): Flow<RampState> = dao.ramp().map { (it ?: Seed.ramp()).toState() }

    suspend fun anchor(id: Long): Anchor? = dao.anchor(id)

    // Setup

    /** Puts Jake's week in as the default, once, before first-run setup. */
    suspend fun seedIfEmpty() {
        if (dao.profileNow() == null) {
            dao.upsertProfile(Seed.profile())
            dao.upsertDayPatterns(Seed.week())
            dao.upsertRamp(Seed.ramp())
            dao.upsertAnchors(Seed.anchors(today()))
            dao.insertUpkeep(Seed.upkeep(today()))
        }
    }

    suspend fun completeSetup() {
        val p = dao.profileNow() ?: Seed.profile()
        dao.upsertProfile(p.copy(startedOn = p.startedOn ?: today()))
    }

    suspend fun saveWeek(days: List<DayPattern>) = dao.upsertDayPatterns(days)

    suspend fun saveAnchor(anchor: Anchor): Long {
        val toSave = if (anchor.id == 0L) anchor.copy(sortOrder = dao.nextSortOrder(), createdOn = today()) else anchor
        return dao.upsertAnchor(toSave).let { if (anchor.id == 0L) it else anchor.id }
    }

    suspend fun setNudges(on: Boolean) {
        val p = dao.profileNow() ?: Seed.profile()
        dao.upsertProfile(p.copy(nudgesOn = on))
    }

    // The log. Never deletes: each tap adds a row and the latest one wins.

    suspend fun done(anchorId: Long, date: LocalDate, smallest: Boolean = false, via: Via = Via.APP) =
        log(Activity(anchorId = anchorId, kind = ActivityKind.DONE, at = now(), via = via, smallest = smallest, forDate = date))

    suspend fun undone(anchorId: Long, date: LocalDate, via: Via = Via.APP) =
        log(Activity(anchorId = anchorId, kind = ActivityKind.UNDONE, at = now(), via = via, forDate = date))

    suspend fun restDay(anchorId: Long, date: LocalDate) =
        log(Activity(anchorId = anchorId, kind = ActivityKind.REST_DAY, at = now(), via = Via.APP, forDate = date))

    suspend fun swap(anchorId: Long, date: LocalDate, to: LocalDate) =
        log(Activity(anchorId = anchorId, kind = ActivityKind.SWAPPED, at = now(), via = Via.APP, forDate = date, swapTo = to))

    suspend fun setRef(ref: String, date: LocalDate, done: Boolean) =
        log(Activity(anchorId = null, kind = if (done) ActivityKind.DONE else ActivityKind.UNDONE, at = now(), via = Via.APP, forDate = date, ref = ref))

    /** Records the wake time from Health Connect, unless it's already the latest one for that day. */
    suspend fun woke(date: LocalDate, at: Instant): Boolean {
        val existing = dao.activitiesSinceNow(date).filter { it.kind == ActivityKind.WOKE && it.forDate == date }.maxByOrNull { it.id }
        if (existing?.at == at) return false
        log(Activity(anchorId = null, kind = ActivityKind.WOKE, at = at, via = Via.HEALTH, forDate = date))
        return true
    }

    private suspend fun log(a: Activity): Long = dao.insertActivity(a)

    // Thoughts

    fun waitingThoughts(): Flow<List<com.norgrove.tend.data.db.Thought>> = dao.waitingThoughts()

    suspend fun waitingThoughtCount(): Int = dao.waitingThoughtCount()

    /** Saves a capture. Blank text saves nothing and returns false. */
    suspend fun saveThought(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        dao.insertThought(com.norgrove.tend.data.db.Thought(text = t, created = now()))
        return true
    }

    /** Edits a waiting thought. Blank text changes nothing. */
    suspend fun editThought(id: Long, text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        dao.updateThoughtText(id, t)
        return true
    }

    /** Clears a thought: it leaves Week and Sennight, but isn't deleted, so Undo can bring it back. */
    suspend fun clearThought(id: Long) = dao.setThoughtTurnedInto(id, THOUGHT_CLEARED)

    suspend fun restoreThought(id: Long) = dao.setThoughtTurnedInto(id, null)

    suspend fun waitingThoughtsNow() = dao.waitingThoughtsNow()

    /**
     * Saves a capture that may hold a photo or a link as well as words. It needs at least one of
     * the three; otherwise nothing is saved and it returns false.
     */
    suspend fun saveThought(text: String, imagePath: String?, url: String?, linkTitle: String?, colour: Int?): Boolean {
        val t = text.trim()
        if (t.isEmpty() && imagePath == null && url == null) return false
        dao.insertThought(
            Thought(text = t, created = now(), imagePath = imagePath, url = url, linkTitle = linkTitle?.trim()?.ifEmpty { null }, colour = colour),
        )
        return true
    }

    // Kept thoughts (phase 6)

    /** The gallery: every thought not cleared, newest first. */
    fun galleryThoughts(): Flow<List<Thought>> = dao.galleryThoughts()

    fun galleryThoughtsFor(projectId: Long): Flow<List<Thought>> = dao.galleryThoughtsFor(projectId)

    /** At the end of Sennight, thoughts that weren't sorted stay in the gallery and stop waiting. */
    suspend fun leaveInGallery(ids: List<Long>) { if (ids.isNotEmpty()) dao.leaveInGallery(ids, today()) }

    /** Takes a let-go thought back to what it was before. */
    suspend fun restoreThoughtTo(id: Long, turnedInto: String?) = dao.setThoughtTurnedInto(id, turnedInto)

    fun thought(id: Long): Flow<Thought?> = dao.thought(id)

    suspend fun setThoughtProject(id: Long, projectId: Long?) = dao.setThoughtProject(id, projectId)

    /** Lets a kept thought go. Like Clear, it's a state, so Undo can bring it back. */
    suspend fun letThoughtGo(id: Long) = dao.setThoughtTurnedInto(id, THOUGHT_CLEARED)

    /** The kept thought Sennight may bring back this week, or null. */
    suspend fun thoughtComingBack(): Thought? {
        val kept = dao.keptThoughtsNow()
        val id = com.norgrove.tend.rules.Thoughts.comesBack(
            kept.mapNotNull { t -> t.keptOn?.let { com.norgrove.tend.rules.KeptThought(t.id, it, t.cameBackOn) } },
            today(),
        ) ?: return null
        return kept.firstOrNull { it.id == id }
    }

    /** Records that a kept thought came back, whatever Jake chose, so it rests for a while. */
    suspend fun thoughtCameBack(id: Long) = dao.thoughtCameBack(id, today())

    companion object {
        const val THOUGHT_KEPT = "kept"
        const val THOUGHT_CLEARED = "cleared"
        const val THOUGHT_UPKEEP = "upkeep"
        fun thoughtGivenDay(date: LocalDate) = "day:$date"
    }

    // Upkeep and loose ends

    fun upkeep(): Flow<List<UpkeepItem>> = dao.upkeep()

    suspend fun saveUpkeep(item: UpkeepItem): Long {
        val toSave = if (item.id == 0L) item.copy(sortOrder = dao.nextUpkeepOrder(), createdOn = today()) else item
        return dao.upsertUpkeep(toSave).let { if (item.id == 0L) it else item.id }
    }

    suspend fun retireUpkeep(item: UpkeepItem) = dao.upsertUpkeep(item.copy(retiredOn = today()))

    suspend fun tickUpkeep(id: Long, date: LocalDate, done: Boolean) = setRef(Upkeep.ref(id), date, done)

    suspend fun addLooseEnd(text: String, date: LocalDate, upkeepId: Long? = null, thoughtId: Long? = null): Long =
        dao.insertLooseEnd(LooseEndItem(text = text.trim(), date = date, upkeepId = upkeepId, thoughtId = thoughtId, created = now()))

    /** Ticking a booking ticks its upkeep too, so the clock resets from the day it happened. */
    suspend fun tickLooseEnd(end: LooseEndItem, done: Boolean) {
        setRef(LooseEnds.ref(end.id), end.date, done)
        end.upkeepId?.let { setRef(Upkeep.ref(it), end.date, done) }
    }

    // Projects and seasons

    suspend fun saveProject(p: Project): Long {
        val toSave = if (p.id == 0L) p.copy(sortOrder = dao.nextProjectOrder(), createdOn = today(), changedOn = today()) else p.copy(changedOn = today())
        return dao.upsertProject(toSave).let { if (p.id == 0L) it else p.id }
    }

    suspend fun addStep(projectId: Long, text: String, hint: String = ""): Long =
        dao.upsertStep(Step(projectId = projectId, sortOrder = dao.nextStepOrder(projectId), text = text.trim(), hint = hint.trim(), createdOn = today()))

    suspend fun saveStep(s: Step) = dao.upsertStep(s)

    /** Where a step's fact came from, and when it was checked (a draft or a recheck Jake approved). */
    suspend fun stepSource(id: Long, source: String, checkedOn: LocalDate, hint: String? = null) {
        dao.stepsNow().firstOrNull { it.id == id }?.let { dao.upsertStep(it.copy(source = source, checkedOn = checkedOn, hint = hint ?: it.hint)) }
    }

    /** A step done on [date], wherever it was ticked. Planned days are kept as they were. */
    suspend fun stepDone(s: Step, done: Boolean, date: LocalDate = today()) =
        dao.upsertStep(s.copy(doneOn = if (done) date else null))

    suspend fun planStep(s: Step, date: LocalDate?) = dao.upsertStep(s.copy(plannedOn = date))

    suspend fun saveSeason(s: Season): Long =
        dao.upsertSeason(if (s.id == 0L) s.copy(createdOn = today()) else s).let { if (s.id == 0L) it else s.id }

    suspend fun deleteSeason(id: Long) = dao.deleteSeason(id)

    /** A thought sorted into a season: the season itself is added in the season editor. */
    suspend fun thoughtToSeasonDone(thought: Thought) = dao.setThoughtTurnedInto(thought.id, "season")

    /** A thought sorted into a project: it waits in Up next, to be set up when Jake's ready. */
    suspend fun thoughtToProject(thought: Thought) {
        saveProject(
            Project(
                name = thought.text, why = "", state = com.norgrove.tend.rules.ProjectState.UP_NEXT, targetDate = null, seasonId = null,
                obstacle = "", ifHard = "", createdOn = today(), changedOn = today(),
            ),
        ).let { dao.setThoughtProject(thought.id, it) }
        dao.setThoughtTurnedInto(thought.id, "project")
    }

    suspend fun setProjectState(id: Long, state: com.norgrove.tend.rules.ProjectState) {
        dao.projectsNow().firstOrNull { it.id == id }?.let { saveProject(it.copy(state = state)) }
    }

    suspend fun confirmSeason(id: Long) {
        dao.seasonsNow().firstOrNull { it.id == id }?.let { dao.upsertSeason(it.copy(confirmed = true)) }
    }

    // Notes about me, and what Claude cost

    fun notes(): Flow<List<com.norgrove.tend.data.db.NoteAboutMe>> = dao.notes()

    suspend fun notesNow() = dao.notesNow()

    suspend fun addNote(text: String) {
        val t = text.trim()
        if (t.isNotEmpty()) dao.upsertNote(com.norgrove.tend.data.db.NoteAboutMe(text = t, added = now()))
    }

    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    fun month(): String = today().toString().take(7)

    fun usage(): Flow<com.norgrove.tend.data.db.AiUsage?> = dao.usage(month())

    suspend fun usageNow() = dao.usageNow(month())

    suspend fun addUsage(input: Long, output: Long, searches: Long, costMicros: Long) {
        val u = dao.usageNow(month()) ?: com.norgrove.tend.data.db.AiUsage(month())
        dao.upsertUsage(u.copy(inputTokens = u.inputTokens + input, outputTokens = u.outputTokens + output, searches = u.searches + searches, costMicros = u.costMicros + costMicros))
    }

    suspend fun keepReflection(weekStart: LocalDate, text: String?) = dao.setReflection(weekStart, text)

    // Sennight

    fun checkIn(weekStart: LocalDate): Flow<CheckIn?> = dao.checkIn(weekStart)

    /** Sorting one thought: given a day (it becomes a loose end), made upkeep, or cleared. */
    suspend fun giveThoughtADay(thought: Thought, date: LocalDate) {
        addLooseEnd(thought.text, date, thoughtId = thought.id)
        dao.setThoughtTurnedInto(thought.id, thoughtGivenDay(date))
    }

    suspend fun thoughtToUpkeep(thought: Thought, everyDays: Int) {
        saveUpkeep(UpkeepItem(name = thought.text, everyDays = everyDays, lastDone = null, createdOn = today()))
        dao.setThoughtTurnedInto(thought.id, THOUGHT_UPKEEP)
    }

    /**
     * Finishing Sennight saves the check-in, next week's chosen days and the wake time. The
     * ramp counts this Sunday as evaluated, so the Sunday-night run doesn't move it again.
     */
    suspend fun finishSennight(
        weekStart: LocalDate,
        feel: String?,
        note: String,
        summary: String,
        nextWeekDays: Map<Long, Set<java.time.DayOfWeek>>,
        wake: LocalTime,
    ) {
        val sunday = weekStart.plusDays(6)
        val nextMonday = weekStart.plusWeeks(1)
        dao.upsertAnchorWeeks(nextWeekDays.map { (id, days) -> AnchorWeek(id, nextMonday, days) })
        val ramp = (dao.rampNow() ?: Seed.ramp())
        val moved = ramp.homeTarget != wake
        dao.upsertRamp(ramp.copy(homeTarget = wake, lastEvaluated = sunday, lastStepped = if (moved) sunday else ramp.lastStepped))
        dao.upsertCheckIn(CheckIn(weekStart, feel, note.trim(), summary, now()))
    }

    // The wake ramp

    suspend fun evaluateRampIfDue(): WakeRamp.Decision? {
        val snap = snapshotNow()
        val due = WakeRamp.dueEvaluation(snap.ramp, java.time.LocalDateTime.now(clock)) ?: return null
        val wakes = wakeTimes(snap.activities)
        val decision = com.norgrove.tend.rules.Seasons.evaluateRamp(snap.ramp, snap.week.toWeek(), wakes, due, snap.seasonSpecs())
        dao.upsertRamp(decision.state.toEntity())
        return decision
    }

    /** The latest wake time recorded for each day. */
    fun wakeTimes(activities: List<Activity>): Map<LocalDate, LocalTime> = activities
        .filter { it.kind == ActivityKind.WOKE }
        .groupBy { it.forDate }
        .mapValues { (_, v) -> v.maxBy { it.id }.at.atZone(zone).toLocalTime() }
}
