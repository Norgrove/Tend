package com.norgrove.tend.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TendDao {
    @Query("SELECT * FROM DayPattern ORDER BY weekday")
    fun dayPatterns(): Flow<List<DayPattern>>

    @Query("SELECT * FROM DayPattern ORDER BY weekday")
    suspend fun dayPatternsNow(): List<DayPattern>

    @Upsert suspend fun upsertDayPatterns(days: List<DayPattern>)

    @Query("SELECT * FROM WakeRamp WHERE id = 0")
    fun ramp(): Flow<WakeRamp?>

    @Query("SELECT * FROM WakeRamp WHERE id = 0")
    suspend fun rampNow(): WakeRamp?

    @Upsert suspend fun upsertRamp(ramp: WakeRamp)

    @Query("SELECT * FROM Anchor ORDER BY sortOrder, id")
    fun anchors(): Flow<List<Anchor>>

    @Query("SELECT * FROM Anchor ORDER BY sortOrder, id")
    suspend fun anchorsNow(): List<Anchor>

    @Query("SELECT * FROM Anchor WHERE id = :id")
    suspend fun anchor(id: Long): Anchor?

    @Upsert suspend fun upsertAnchor(anchor: Anchor): Long

    @Upsert suspend fun upsertAnchors(anchors: List<Anchor>)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM Anchor")
    suspend fun nextSortOrder(): Int

    @Insert suspend fun insertActivity(activity: Activity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertActivities(activities: List<Activity>)

    /** The log from [since] on: enough for the week strip, the comeback and the ramp. */
    @Query("SELECT * FROM Activity WHERE forDate >= :since ORDER BY at, id")
    fun activitiesSince(since: LocalDate): Flow<List<Activity>>

    @Query("SELECT * FROM Activity WHERE forDate >= :since ORDER BY at, id")
    suspend fun activitiesSinceNow(since: LocalDate): List<Activity>

    @Query("SELECT * FROM Activity ORDER BY at, id")
    suspend fun allActivities(): List<Activity>

    @Query("SELECT * FROM Profile WHERE id = 0")
    fun profile(): Flow<Profile?>

    @Query("SELECT * FROM Profile WHERE id = 0")
    suspend fun profileNow(): Profile?

    @Upsert suspend fun upsertProfile(profile: Profile)

    @Insert suspend fun insertThought(thought: Thought): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertThoughts(thoughts: List<Thought>)

    /** Thoughts waiting for Sennight, newest first. */
    @Query("SELECT * FROM Thought WHERE turnedInto IS NULL ORDER BY created DESC, id DESC")
    fun waitingThoughts(): Flow<List<Thought>>

    @Query("UPDATE Thought SET text = :text WHERE id = :id")
    suspend fun updateThoughtText(id: Long, text: String)

    @Query("UPDATE Thought SET turnedInto = :turnedInto WHERE id = :id")
    suspend fun setThoughtTurnedInto(id: Long, turnedInto: String?)

    @Query("SELECT COUNT(*) FROM Thought WHERE turnedInto IS NULL")
    suspend fun waitingThoughtCount(): Int

    @Query("SELECT * FROM Thought ORDER BY created, id")
    suspend fun allThoughts(): List<Thought>

    @Query("DELETE FROM Thought") suspend fun clearThoughts()

    @Query("SELECT * FROM Thought WHERE turnedInto IS NULL ORDER BY created, id")
    suspend fun waitingThoughtsNow(): List<Thought>

    /** The gallery: every thought that hasn't been cleared, newest first, sorted or not. */
    @Query("SELECT * FROM Thought WHERE turnedInto IS NULL OR turnedInto != 'cleared' ORDER BY created DESC, id DESC")
    fun galleryThoughts(): Flow<List<Thought>>

    /** Thoughts left in the gallery without being sorted. Only these can come back in Sennight. */

    @Query("SELECT * FROM Thought WHERE turnedInto = 'kept' ORDER BY keptOn DESC, id DESC")
    suspend fun keptThoughtsNow(): List<Thought>

    @Query("SELECT * FROM Thought WHERE (turnedInto IS NULL OR turnedInto != 'cleared') AND projectId = :projectId ORDER BY created DESC, id DESC")
    fun galleryThoughtsFor(projectId: Long): Flow<List<Thought>>

    @Query("SELECT * FROM Thought WHERE id = :id")
    fun thought(id: Long): Flow<Thought?>

    @Query("SELECT * FROM Thought WHERE id = :id")
    suspend fun thoughtNow(id: Long): Thought?

    @Query("UPDATE Thought SET turnedInto = 'kept', keptOn = :on, projectId = :projectId WHERE id = :id")
    suspend fun keepThought(id: Long, on: LocalDate, projectId: Long?)

    /** Thoughts still waiting at the end of Sennight stay in the gallery, unsorted. */
    @Query("UPDATE Thought SET turnedInto = 'kept', keptOn = :on WHERE turnedInto IS NULL AND id IN (:ids)")
    suspend fun leaveInGallery(ids: List<Long>, on: LocalDate)

    @Query("UPDATE Thought SET projectId = :projectId WHERE id = :id")
    suspend fun setThoughtProject(id: Long, projectId: Long?)

    @Query("UPDATE Thought SET cameBackOn = :on WHERE id = :id")
    suspend fun thoughtCameBack(id: Long, on: LocalDate)

    // Upkeep, loose ends, Sennight

    @Query("SELECT * FROM UpkeepItem WHERE retiredOn IS NULL ORDER BY sortOrder, id")
    fun upkeep(): Flow<List<UpkeepItem>>

    @Query("SELECT * FROM UpkeepItem ORDER BY sortOrder, id")
    suspend fun allUpkeep(): List<UpkeepItem>

    @Upsert suspend fun upsertUpkeep(item: UpkeepItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertUpkeep(items: List<UpkeepItem>)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM UpkeepItem")
    suspend fun nextUpkeepOrder(): Int

    @Query("SELECT * FROM LooseEndItem WHERE date >= :since ORDER BY date, id")
    fun looseEndsSince(since: LocalDate): Flow<List<LooseEndItem>>

    @Query("SELECT * FROM LooseEndItem WHERE date >= :since ORDER BY date, id")
    suspend fun looseEndsSinceNow(since: LocalDate): List<LooseEndItem>

    @Query("SELECT * FROM LooseEndItem ORDER BY date, id")
    suspend fun allLooseEnds(): List<LooseEndItem>

    @Insert suspend fun insertLooseEnd(item: LooseEndItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLooseEnds(items: List<LooseEndItem>)

    @Query("SELECT * FROM CheckIn WHERE weekStart = :weekStart")
    fun checkIn(weekStart: LocalDate): Flow<CheckIn?>

    @Query("SELECT * FROM CheckIn ORDER BY weekStart")
    suspend fun allCheckIns(): List<CheckIn>

    @Upsert suspend fun upsertCheckIn(checkIn: CheckIn)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCheckIns(items: List<CheckIn>)

    @Query("SELECT * FROM AnchorWeek WHERE weekStart >= :since")
    fun anchorWeeksSince(since: LocalDate): Flow<List<AnchorWeek>>

    @Query("SELECT * FROM AnchorWeek WHERE weekStart >= :since")
    suspend fun anchorWeeksSinceNow(since: LocalDate): List<AnchorWeek>

    @Query("SELECT * FROM AnchorWeek ORDER BY weekStart, anchorId")
    suspend fun allAnchorWeeks(): List<AnchorWeek>

    @Upsert suspend fun upsertAnchorWeeks(items: List<AnchorWeek>)

    // Projects, steps, seasons

    @Query("SELECT * FROM Project ORDER BY sortOrder, id")
    fun projects(): Flow<List<Project>>

    @Query("SELECT * FROM Project ORDER BY sortOrder, id")
    suspend fun projectsNow(): List<Project>

    @Upsert suspend fun upsertProject(p: Project): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertProjects(items: List<Project>)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM Project")
    suspend fun nextProjectOrder(): Int

    @Query("SELECT * FROM Step ORDER BY projectId, sortOrder, id")
    fun steps(): Flow<List<Step>>

    @Query("SELECT * FROM Step ORDER BY projectId, sortOrder, id")
    suspend fun stepsNow(): List<Step>

    @Upsert suspend fun upsertStep(s: Step): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSteps(items: List<Step>)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM Step WHERE projectId = :projectId")
    suspend fun nextStepOrder(projectId: Long): Int

    @Query("SELECT * FROM Season ORDER BY start, id")
    fun seasons(): Flow<List<Season>>

    @Query("SELECT * FROM Season ORDER BY start, id")
    suspend fun seasonsNow(): List<Season>

    @Upsert suspend fun upsertSeason(s: Season): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSeasons(items: List<Season>)

    @Query("DELETE FROM Season WHERE id = :id") suspend fun deleteSeason(id: Long)

    @Query("SELECT * FROM NoteAboutMe ORDER BY added, id")
    fun notes(): Flow<List<NoteAboutMe>>

    @Query("SELECT * FROM NoteAboutMe ORDER BY added, id")
    suspend fun notesNow(): List<NoteAboutMe>

    @Upsert suspend fun upsertNote(n: NoteAboutMe): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertNotes(items: List<NoteAboutMe>)

    @Query("DELETE FROM NoteAboutMe WHERE id = :id") suspend fun deleteNote(id: Long)

    @Query("DELETE FROM NoteAboutMe") suspend fun clearNotes()

    @Query("SELECT * FROM AiUsage WHERE month = :month")
    fun usage(month: String): Flow<AiUsage?>

    @Query("SELECT * FROM AiUsage WHERE month = :month")
    suspend fun usageNow(month: String): AiUsage?

    @Upsert suspend fun upsertUsage(u: AiUsage)

    @Query("UPDATE CheckIn SET reflection = :text WHERE weekStart = :weekStart")
    suspend fun setReflection(weekStart: LocalDate, text: String?)

    @Query("DELETE FROM Project") suspend fun clearProjects()
    @Query("DELETE FROM Step") suspend fun clearSteps()
    @Query("DELETE FROM Season") suspend fun clearSeasons()

    @Query("DELETE FROM UpkeepItem") suspend fun clearUpkeep()
    @Query("DELETE FROM LooseEndItem") suspend fun clearLooseEnds()
    @Query("DELETE FROM CheckIn") suspend fun clearCheckIns()
    @Query("DELETE FROM AnchorWeek") suspend fun clearAnchorWeeks()

    @Query("DELETE FROM Activity") suspend fun clearActivities()
    @Query("DELETE FROM Anchor") suspend fun clearAnchors()
    @Query("DELETE FROM DayPattern") suspend fun clearDayPatterns()
    @Query("DELETE FROM WakeRamp") suspend fun clearRamp()
    @Query("DELETE FROM Profile") suspend fun clearProfile()

    /** Import replaces everything at once, so a half-read file can't leave a mix. */
    @Transaction
    suspend fun replaceAll(
        profile: Profile?,
        ramp: WakeRamp?,
        days: List<DayPattern>,
        anchors: List<Anchor>,
        activities: List<Activity>,
        thoughts: List<Thought>,
        upkeep: List<UpkeepItem> = emptyList(),
        looseEnds: List<LooseEndItem> = emptyList(),
        checkIns: List<CheckIn> = emptyList(),
        anchorWeeks: List<AnchorWeek> = emptyList(),
        projects: List<Project> = emptyList(),
        steps: List<Step> = emptyList(),
        seasons: List<Season> = emptyList(),
        notes: List<NoteAboutMe> = emptyList(),
    ) {
        clearProjects(); clearSteps(); clearSeasons(); clearNotes()
        clearActivities(); clearAnchors(); clearDayPatterns(); clearRamp(); clearProfile(); clearThoughts()
        clearUpkeep(); clearLooseEnds(); clearCheckIns(); clearAnchorWeeks()
        profile?.let { upsertProfile(it) }
        ramp?.let { upsertRamp(it) }
        upsertDayPatterns(days)
        upsertAnchors(anchors)
        insertActivities(activities)
        insertThoughts(thoughts)
        insertUpkeep(upkeep)
        insertLooseEnds(looseEnds)
        insertCheckIns(checkIns)
        upsertAnchorWeeks(anchorWeeks)
        insertProjects(projects)
        insertSteps(steps)
        insertSeasons(seasons)
        insertNotes(notes)
    }
}
