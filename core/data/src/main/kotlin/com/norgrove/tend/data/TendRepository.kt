package com.norgrove.tend.data

import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.db.Profile
import com.norgrove.tend.data.db.TendDao
import com.norgrove.tend.data.db.Via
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
)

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
        dao.profile(),
        dao.ramp(),
        dao.dayPatterns(),
        dao.anchors(),
        dao.activitiesSince(today().minusDays(window)),
    ) { profile, ramp, week, anchors, activities ->
        TendSnapshot(profile, (ramp ?: Seed.ramp()).toState(), week.ifEmpty { Seed.week() }, anchors, activities)
    }.distinctUntilChanged()

    suspend fun snapshotNow(): TendSnapshot = TendSnapshot(
        dao.profileNow(),
        (dao.rampNow() ?: Seed.ramp()).toState(),
        dao.dayPatternsNow().ifEmpty { Seed.week() },
        dao.anchorsNow(),
        dao.activitiesSinceNow(today().minusDays(window)),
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

    companion object {
        const val THOUGHT_CLEARED = "cleared"
    }

    // The wake ramp

    suspend fun evaluateRampIfDue(): WakeRamp.Decision? {
        val snap = snapshotNow()
        val due = WakeRamp.dueEvaluation(snap.ramp, java.time.LocalDateTime.now(clock)) ?: return null
        val wakes = wakeTimes(snap.activities)
        val decision = WakeRamp.evaluate(snap.ramp, snap.week.toWeek(), wakes, due)
        dao.upsertRamp(decision.state.toEntity())
        return decision
    }

    /** The latest wake time recorded for each day. */
    fun wakeTimes(activities: List<Activity>): Map<LocalDate, LocalTime> = activities
        .filter { it.kind == ActivityKind.WOKE }
        .groupBy { it.forDate }
        .mapValues { (_, v) -> v.maxBy { it.id }.at.atZone(zone).toLocalTime() }
}
